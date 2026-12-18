"""
整张图的装配处: 把总控、5 位专家、汇总节点拼成一条能跑通的流水线

画出来就是这条线:
START -> supervisor(总控选路) -> 一位专家干活 -> 回 supervisor -> ... -> respond(汇总作答) -> END

这个文件只干一件事:
state.py 定了留言板长什么样, nodes.py 写了总控和汇总两个手写节点, tools/ 里备好了 5 套工具,
prompts.py 备好了 5 段岗位说明; 本文件把它们拼起来——谁挂哪些工具、干完往哪走、最后由谁收尾。

三个设计要点:

1. 专家不是手写的, 是现搭的
   5 位专家都用 create_agent 现搭出来: 给一份模型 + 一套工具 + 一段岗位说明,
   它就成了一块"会自己反复调工具、直到答得上来"的小图, 直接当节点挂进大图。
   每位专家只挂自己领域的工具: 工具给多了模型容易挑错手, 比如拿收货工具去答询价问题。

2. 专家干完一律回总控
   不写"寻源之后接履约"这种死路线: 下一位该派谁, 要看上一轮结论才知道, 交给总控判断;
   总控在 nodes.py 里已经限了一轮最多派 4 位, 派满就强制收尾, 不会两位专家互相踢皮球转圈。

3. 图不挂 checkpointer(框架自带的存档器)
   存档器会替我们把中间状态写进它自己的表, 我们不想要: 会话历史存在自己的三张表里,
   每次请求由服务层"读历史 -> 把图和本轮提问一起跑一遍 -> 把结果写回表", 图本身不留任何状态。
   代价是不能用 interrupt() 中途暂停等人确认, 所以人工确认改成了"待确认卡片"那套做法(见 tools/action.py)。

4. 工具报错不炸图
   框架自带的工具节点只兜"参数写错"这一类, 咱们工具抛的业务异常(询价单不存在、SpringBoot 连不上)
   会一路冒出去把整轮对话打断。所以每位专家都挂一个 ToolErrorMiddleware:
   业务异常转成一条中文工具消息交回模型, 让它如实告诉用户; 其它意外照旧抛给服务层兜底。

为什么图要懒编译(第一次用到才编译):
没填 LLM key 时服务也得能正常启动; 如果一 import 就装配编译, 建模型客户端那一步就可能报错, 整个服务跟着起不来。
改成 get_graph() 里"第一次要跑图才编译", 不跑 AI 接口就不会碰模型。
"""
from langchain.agents import create_agent  # 第三方: 把"模型 + 工具 + 岗位说明"包成一块会自己调工具的专家
from langchain.agents.middleware import ToolErrorMiddleware  # 第三方: 工具抛异常时转成一条错误消息交回模型, 不让整轮对话炸掉
from langgraph.graph import END, START, StateGraph  # 第三方: 拼图用的三样东西(入口标记 / 出口标记 / 图本身)

from agent.llm_client import get_llm  # 项目内: 取模型客户端(全项目共用一份)
from agent.nodes import respond_node, supervisor_node  # 项目内: 两个手写节点(总控选路 / 汇总作答)
from agent.prompts import (  # 项目内: 5 段岗位说明, 每段对应一位专家
    ACTION_PROMPT,  # 流程办理专家: 参数不全先反问, 只生成待确认卡片
    ANALYSIS_PROMPT,  # 数据分析专家: 数量、分布、排名、汇总
    FULFILLMENT_PROMPT,  # 履约交付专家: 订单、合同、收货
    SOURCING_PROMPT,  # 寻源询价专家: 申请、询价、比价
    SUPPLIER_PROMPT,  # 供应商物料专家: 档案、附件、物料、价目
)
from agent.state import EXPERT_NAMES, AgentState  # 项目内: 专家名单(节点名唯一出处)、留言板类型
from agent.tools.action import (  # 项目内: 流程办理的 6 个写工具(只落待确认卡片, 不直接改数据)
    award_inquiry,  # 询价定标
    convert_inquiry_to_order,  # 询价转订单
    convert_requirement_to_inquiry,  # 申请转询价
    publish_inquiry,  # 发布询价
    submit_purchase_order,  # 提交采购订单
    submit_purchase_requirement,  # 提交采购申请
)
from agent.tools.analysis import (  # 项目内: 数据分析的 4 个统计工具
    count_inquiries_by_status,  # 询价按状态计数
    count_pending_approvals,  # 待审批申请/订单/合同各有多少
    rank_suppliers_by_award,  # 已定标询价按供应商排名
    summarize_order_amount,  # 订单按供应商汇总金额
)
from agent.tools.fulfillment import (  # 项目内: 履约交付的 6 个只读工具
    get_contract,  # 查一份合同的详情
    get_order,  # 查一张订单的详情
    list_receivable_orders,  # 查还能收货的订单
    query_contracts,  # 查合同列表
    query_orders,  # 查采购订单列表
    query_receipts,  # 查收货单列表
)
from agent.tools.sourcing import (  # 项目内: 寻源询价的 6 个只读工具
    get_inquiry,  # 查一张询价单的详情
    get_purchase_requirement,  # 查一张采购申请的详情
    get_quotation_comparison,  # 查一张询价的比价结果
    query_inquiries,  # 查询价单列表
    query_purchase_requirements,  # 查采购申请列表
    query_quotations,  # 查一张询价下各家原始报价
)
from agent.tools.supplier import (  # 项目内: 供应商物料的 5 个只读工具
    get_supplier,  # 查一家供应商的详情
    get_supplier_files,  # 查一家供应商的资质附件
    query_materials,  # 查物料列表
    query_price_list,  # 查采购价目(协议价)
    query_suppliers,  # 查供应商列表
)
from core.exceptions import ApiError  # 项目内: 业务异常(消息就是给模型和用户看的中文)


def _tool_error_text(exc: Exception, request) -> str | None:
    """工具执行出错时给模型看的说明: 业务/网络异常转成中文交回模型, 其它异常继续抛

    :param exc: 工具函数里抛出来的异常
    :param request: 这一次工具调用的请求(带工具名和参数, 这里用不到, 是框架规定的位置参数)
    :return: 一段中文说明(框架会把它包成 status=error 的工具消息); 返回 None 表示不接这个异常
    """
    if isinstance(exc, ApiError):  # 业务校验失败或 SpringBoot 连不上: 原因本身已经是中文
        return f"工具执行失败: {exc.msg}。请把这个原因如实告诉用户, 不许编造数据, 也不要重复调用同一个工具。"
    return None  # 程序 bug 之类不归模型处理, 照旧抛出去由服务层发 error 事件


# 5 位专家共用一份: 这个中间件不存状态, 挂到哪个专家身上行为都一样
_TOOL_ERROR_MIDDLEWARE = ToolErrorMiddleware(on_error=_tool_error_text)


_graph = None  # 编译好的图只留一份: 编译一次就够用, 每次请求重新装配纯属浪费时间


def get_graph():
    """取这张图: 第一次调用时才装配编译, 之后直接给缓存好的那一份"""
    global _graph  # 要往模块级的缓存里写, 得先声明一下
    if _graph is not None:  # 之前编译过: 直接复用, 全进程共用同一张图
        return _graph

    builder = StateGraph(AgentState)  # 建一张空图, 并告诉它留言板上只有 messages(对话) 和 visited(派过谁) 两样东西

    builder.add_node("supervisor", supervisor_node)  # 总控: 手写节点, 看一眼对话决定下一位派谁, 派满 4 位就收尾

    builder.add_node(  # 寻源询价专家: 采购申请 / 询价单 / 报价与比价
        "sourcing",  # 节点名, 必须和 EXPERT_NAMES 里的英文名一字不差
        create_agent(  # 现搭一位专家: 模型 + 自己领域的工具 + 岗位说明
            model=get_llm(),  # 模型: 全项目共用一份客户端, 换模型只改 .env
            tools=[  # 只挂本领域的 6 个只读工具, 一个都不改数据
                query_purchase_requirements,  # 查采购申请列表
                get_purchase_requirement,  # 查一张采购申请的详情
                query_inquiries,  # 查询价单列表
                get_inquiry,  # 查一张询价单的详情
                get_quotation_comparison,  # 查一张询价的比价结果
                query_quotations,  # 查一张询价下各家原始报价
            ],
            middleware=[_TOOL_ERROR_MIDDLEWARE],  # 工具报错交回模型: 业务/网络异常转成中文, 别把整轮对话打断
            system_prompt=SOURCING_PROMPT,  # 岗位说明: 负责什么、什么情况用哪个工具
            name="sourcing",  # 名字要和 EXPERT_NAMES 一致: 专家产出的结论会带上它, 汇总时据此标明是哪位查到的
        ),
    )

    builder.add_node(  # 供应商物料专家: 供应商档案 / 资质附件 / 物料 / 价目
        "supplier",  # 节点名
        create_agent(  # 现搭一位专家
            model=get_llm(),  # 模型
            tools=[  # 只挂本领域的 5 个只读工具
                query_suppliers,  # 查供应商列表
                get_supplier,  # 查一家供应商的详情
                get_supplier_files,  # 查一家供应商的资质附件
                query_materials,  # 查物料列表
                query_price_list,  # 查采购价目(协议价)
            ],
            middleware=[_TOOL_ERROR_MIDDLEWARE],  # 工具报错交回模型: 业务/网络异常转成中文, 别把整轮对话打断
            system_prompt=SUPPLIER_PROMPT,  # 岗位说明
            name="supplier",  # 名字要和 EXPERT_NAMES 一致
        ),
    )

    builder.add_node(  # 履约交付专家: 采购订单 / 合同 / 收货
        "fulfillment",  # 节点名
        create_agent(  # 现搭一位专家
            model=get_llm(),  # 模型
            tools=[  # 只挂本领域的 6 个只读工具
                query_orders,  # 查采购订单列表
                get_order,  # 查一张订单的详情
                query_contracts,  # 查合同列表
                get_contract,  # 查一份合同的详情
                query_receipts,  # 查收货单列表
                list_receivable_orders,  # 查还能收货的订单
            ],
            middleware=[_TOOL_ERROR_MIDDLEWARE],  # 工具报错交回模型: 业务/网络异常转成中文, 别把整轮对话打断
            system_prompt=FULFILLMENT_PROMPT,  # 岗位说明
            name="fulfillment",  # 名字要和 EXPERT_NAMES 一致
        ),
    )

    builder.add_node(  # 数据分析专家: 要数量、要分布、要排名、要汇总的问题都归它
        "analysis",  # 节点名
        create_agent(  # 现搭一位专家
            model=get_llm(),  # 模型
            tools=[  # 只挂本领域的 4 个统计工具(在 Python 里聚合, 不直连数据库)
                count_inquiries_by_status,  # 询价按状态计数
                rank_suppliers_by_award,  # 已定标询价按供应商排名
                summarize_order_amount,  # 订单按供应商汇总金额
                count_pending_approvals,  # 待审批数量
            ],
            middleware=[_TOOL_ERROR_MIDDLEWARE],  # 工具报错交回模型: 业务/网络异常转成中文, 别把整轮对话打断
            system_prompt=ANALYSIS_PROMPT,  # 岗位说明
            name="analysis",  # 名字要和 EXPERT_NAMES 一致
        ),
    )

    builder.add_node(  # 流程办理专家: 负责"要去做"的动作, 但只生成待确认卡片, 不直接改数据
        "action",  # 节点名
        create_agent(  # 现搭一位专家
            model=get_llm(),  # 模型
            tools=[  # 挂本领域的 6 个写工具: 每个只往待确认表落一条记录, 用户点确认后才真正执行
                submit_purchase_requirement,  # 提交采购申请
                convert_requirement_to_inquiry,  # 申请转询价
                publish_inquiry,  # 发布询价
                award_inquiry,  # 询价定标
                convert_inquiry_to_order,  # 询价转订单
                submit_purchase_order,  # 提交采购订单
            ],
            middleware=[_TOOL_ERROR_MIDDLEWARE],  # 工具报错交回模型: 业务/网络异常转成中文, 别把整轮对话打断
            system_prompt=ACTION_PROMPT,  # 岗位说明: 参数不全先反问, 返回待确认后只能说"请确认"
            name="action",  # 名字要和 EXPERT_NAMES 一致
        ),
    )

    builder.add_node("respond", respond_node)  # 汇总: 手写节点, 把这一轮专家结论讲成用户看得懂的一段话

    builder.add_edge(START, "supervisor")  # 进门先找总控: 刚进来还不知道这句话该交给谁办

    for name in EXPERT_NAMES:  # 每位专家干完都回总控: 由它判断结论够不够、要不要再派一位
        builder.add_edge(name, "supervisor")  # 名单只在 state.py 写一遍, 这里不重复写 5 行, 加专家时不用改这里

    builder.add_edge("respond", END)  # 汇总写完就结束: respond 是这张图的最后一站

    _graph = builder.compile()  # 编译成能跑的图; 全程不传 checkpointer, 历史由我们自己的表管
    return _graph  # 交给服务层去 astream
