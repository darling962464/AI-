"""
图节点: 整张图里只有这两个节点是手写的, 5 位专家都是自动干活的手脚

为什么单独一个文件:
一张图里有两类角色, 分法完全不同:
- 专家(寻源 / 供应商 / 履约 / 分析 / 办理): 自己会调工具, 在 graph.py 里用 create_agent 挂上就行, 这里不写;
- 手写节点: 一个是"总控"(决定这句话接下来交给谁), 一个是"汇总"(把专家带回来的结论讲成人话)。
这两种活儿没有现成组件可用, 所以单独放一个文件, 改的时候不用翻 graph.py。

一次提问在图里怎么走:
START -> supervisor(总控选路) -> 一位专家干活 -> 回 supervisor 继续判断 -> ... -> respond(汇总作答) -> END

三个设计要点:

1. 选路用 Command 直接说"下一站去哪", 不写条件边
   下一位派谁只有问过模型才知道, 写死在边里反而要绕圈子;
   所以节点直接返回 Command(goto="谁"), 相当于总控自己报了下一站。

2. 一轮最多派 4 位专家
   两位专家都说"不归我管"时容易互相踢皮球, 没有上限图就一直转;
   而且每多派一位就多一轮模型调用, 时间和费用都翻倍, 派满就强制收尾。

3. 只有 respond 的字会流到前端
   专家干活时也会大段输出(工具参数、中间结论), 那些是素材, 不该直接给用户看;
   服务层只放行这个节点产生的文字, 用户看到的就是最后这一段完整答复。

拿专家结论时为什么要过滤:
专家内部会把"我要调工具""工具返回了什么"也记进 messages, 这些不是结论;
真正的结论是最后那条不带 tool_calls 的 AI 消息, 汇总时只认这种消息,
否则工具返回的原始 JSON 会被当成结论抄给用户。

改的规矩:
- 提示词一律在 prompts.py, 这里只 import, 不在节点里临时拼一段长提示词;
- 专家名单一律认 state.py 的 EXPERT_NAMES / AGENT_LABELS, 这里不重复写死名字。
"""
from langchain_core.exceptions import OutputParserException  # 第三方: 结构化输出解析失败时抛的异常(重试要用它判断)
from langchain_core.messages import AIMessage, HumanMessage, SystemMessage  # 第三方: 三种消息(用户说的 / AI 说的 / 系统设定)
from langgraph.config import get_stream_writer  # 第三方: 图运行中往前端推自定义事件(时间线就靠它)
from langgraph.types import Command  # 第三方: 节点直接指定"下一步去哪"的返回值
from pydantic import ValidationError  # 第三方: 字段校验失败时抛的异常(重试要用它判断)

from agent.llm_client import get_llm  # 项目内: 取模型客户端(全项目共用一份)
from agent.prompts import RESPOND_PROMPT, SUPERVISOR_PROMPT  # 项目内: 总控选路、汇总作答两段提示词
from agent.state import AGENT_LABELS, EXPERT_NAMES, AgentState, RouteDecision  # 项目内: 留言板类型、专家名单、选路输出格式


MAX_EXPERTS_PER_TURN = 4  # 一轮最多派几位专家: 到数就强制收尾, 防止专家互相踢皮球把图转成死循环


async def supervisor_node(state: AgentState) -> Command:
    """总控: 看一眼对话, 决定下一位派谁; 派满 4 位就直接收尾"""
    messages = state.get("messages") or []  # 留言板上现有的对话(历史 + 本轮提问); 万一为空就兜成空列表
    visited = state.get("visited") or []  # 本轮已经派过哪些专家; 新提问进来时没有这个字段, 兜成空列表

    # 派满 4 位: 不再问模型, 直接去汇总 —— 这时候再判断也是白烧钱, 而且很可能陷入"你推我我推你"的循环
    if len(visited) >= MAX_EXPERTS_PER_TURN:
        reason = f"本轮已经调度 {len(visited)} 位专家, 不再派新的, 直接汇总答复"  # 前端时间线上显示的理由
        try:  # 只有图在跑的时候才有推送通道, 单独调用这个函数做自检时没有
            get_stream_writer()({  # 推 route 事件: 前端时间线显示"这轮到此为止, 开始作答"
                "type": "route",  # 事件类型: 前端按它区分"派了谁"
                "agent": "respond",  # 交给谁: 汇总节点
                "label": AGENT_LABELS["respond"],  # 中文名: 时间线上显示"答复汇总"
                "reason": reason,  # 为什么: 专家派满了
            })
        except (RuntimeError, KeyError):  # 图外跑时 langgraph 找不到运行环境, 跳过即可, 不影响选路结果
            pass
        return Command(goto="respond")  # 直接收尾, visited 不用再改

    # 本轮进度: 让总控知道哪些专家已经派过了, 别重复派; 空白对话时也要有个说法, 不能让它自己猜
    if visited:  # 已经派过专家: 把中文名报一遍, 结论够用就选 respond
        tried = "、".join(AGENT_LABELS[name] for name in visited)  # 已派过的专家中文名, 用顿号连成一句
        progress = f"已经派过 {len(visited)} 位({tried}), 结论够回答用户就选 respond, 不要重复派同一位。"  # 进度说明
    else:  # 一位都没派: 按判定标准挑第一位
        progress = "还一位都没派, 按上面的判定标准选第一位专家; 寒暄和闲聊直接选 respond。"  # 进度说明

    # 给总控看的材料: 第一段是岗位设定, 后面是最近 20 条对话
    # 只留"用户说的"和"不带 tool_calls 的 AI 说的": 工具调用与工具返回是专家干活的过程, 总控看了只会被参数带偏
    routing_messages = [  # 按顺序拼好的消息列表, 直接喂给模型
        SystemMessage(content=SUPERVISOR_PROMPT + "\n本轮调度进度: " + progress),  # 岗位说明 + 本轮进度
    ]
    for message in messages[-20:]:  # 只带最近 20 条: 更早的历史对"这句话交给谁"没有帮助, 还白占上下文
        if isinstance(message, HumanMessage):  # 用户说的: 原样带上, 总控要靠它判断意图
            routing_messages.append(message)
        elif isinstance(message, AIMessage) and not message.tool_calls and message.text.strip():  # AI 说的: 只留最终结论
            routing_messages.append(message)  # 带 tool_calls 的是"我要调工具", 正文空的也别塞给模型

    # 让模型按 RouteDecision 的字段回答"下一位派谁、为什么": 结构化输出保证拿到的是程序能解析的对象, 不是一段自由发挥的话
    # 给一次重试: DeepSeek 偶尔把 JSON Schema 原样回吐, 校验一失败就会把整轮对话打断, 不值得为它整轮作废
    for attempt in range(2):  # 第一次 + 一次重试, 两次都坏就不再硬撑
        try:  # 正常路径: 拿到决策对象就跳出循环
            decision = await get_llm().with_structured_output(RouteDecision).ainvoke(routing_messages)  # 结构化选路
            break  # 拿到了, 后面直接用
        except (ValidationError, OutputParserException):  # 只接"输出格式不对"这一类, 超时/网络错误照旧抛出去
            if attempt == 1:  # 重试也失败: 抛给服务层, 由它转成一条中文 error 事件
                raise  # 第二次还坏, 不再兜

    try:  # 推送通道只在图运行中存在
        get_stream_writer()({  # 推 route 事件: 前端时间线显示"这轮派了谁、为什么"
            "type": "route",  # 事件类型
            "agent": decision.next_agent,  # 派给谁(英文名, 前端按它给时间线配色)
            "label": AGENT_LABELS.get(decision.next_agent, decision.next_agent),  # 中文名, 时间线上直接显示
            "reason": decision.reason,  # 一句话理由, 让用户看懂为什么派给它
        })
    except (RuntimeError, KeyError):  # 图外跑没有推送通道, 不影响选路
        pass

    return Command(  # 一边告诉图下一步去哪, 一边把"派过谁"记到留言板上
        goto=decision.next_agent,  # 下一位节点名: 必须是 graph.py 里挂过的名字
        update={"visited": visited + [decision.next_agent]},  # 记一笔已派过, 派满 4 位后总控就强制收尾
    )


async def respond_node(state: AgentState) -> dict:
    """汇总: 把这一轮专家带回来的结论组织成用户看得懂的一段话(用户看到的正文就出自这里)"""
    messages = state.get("messages") or []  # 留言板上的全部消息
    visited = state.get("visited") or []  # 本轮派过哪些专家, 顺序就是专家干活的顺序

    # 本轮的问题 = 最后一条"用户说的"消息; 它之前的都是历史, 不用再翻出来
    last_human_index = -1  # 先假设没找到, 下面从后往前找
    for index in range(len(messages) - 1, -1, -1):  # 从最后一条往前扫
        if isinstance(messages[index], HumanMessage):  # 找到最近一条用户消息
            last_human_index = index  # 记下位置: 它后面的消息就是这一轮专家留下的
            break  # 找到就停, 不用继续往前
    question = messages[last_human_index].text.strip() if last_human_index >= 0 else "（这一轮没有收到用户提问）"  # 用户原话, 一个字都不改

    # 专家结论 = 提问之后那些"没带 tool_calls、正文不为空"的 AI 消息
    # 带 tool_calls 的是"我要调工具", 工具返回的又是另一类消息, 都不是结论, 抄给用户只会变成一堆原始 JSON
    conclusions = [  # 这一轮真正拿得出手的结论
        message
        for message in messages[last_human_index + 1:]  # 只看提问之后的消息, 前面的历史不算数
        if isinstance(message, AIMessage) and not message.tool_calls and message.text.strip()  # 只要最终结论
    ]

    if conclusions:  # 有结论: 逐条贴上岗位中文名, 汇总时能说清"这条是哪位查到的"
        pieces = []  # 每段结论的文本
        for index, message in enumerate(conclusions):  # 按出现顺序逐条整理
            # 专家内部写回消息时不带名字, 但专家是按 visited 的顺序一位一位跑完的, 第 N 条结论就对应 visited 的第 N 位
            expert = message.name if message.name in EXPERT_NAMES else (visited[index] if index < len(visited) else "")  # 先看自带名字, 没有就按顺序补
            pieces.append(f"【{AGENT_LABELS.get(expert, '专家')}的结论】\n{message.text.strip()}")  # 贴上中文岗位名, 正文原样保留
        material = "\n\n".join(pieces)  # 多条结论之间空一行, 模型看得清是两码事
    else:  # 一条结论都没有: 寒暄、问助手能做什么、或者专家什么都没查回来
        material = "（这一轮没有派出专家, 也没有任何结论; 按提示词第 7 条处理: 寒暄就介绍能力, 业务问题就请用户补充信息, 一个字都不许编）"

    # 只给模型两样东西: 用户这一句原话 + 本轮结论。历史不进这段话, 免得模型拿旧答案套新问题
    answer = await get_llm().ainvoke([  # 这个调用产生的文字带 langgraph_node="respond" 标记, 服务层只放行它
        SystemMessage(content=RESPOND_PROMPT),  # 汇总的写作规矩(先给结论、金额带单位、状态说中文、不许编数据)
        HumanMessage(  # 材料: 提问 + 结论, 两段各自标明, 模型不会搞混哪句是谁说的
            content=f"【用户最近一次提问】\n{question}\n\n【本轮专家结论】\n{material}"
        ),
    ])

    return {"messages": [answer]}  # 最终答复记到留言板上, 服务层直接从 updates 里取这段文本入库
