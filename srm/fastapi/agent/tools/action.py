"""
流程办理专家(action)的写工具: 6 个"会改数据"的动作, 但这里一个都不真的改

为什么不能直接改:
用户说"把这张询价发布了吧", 模型如果立刻去调写接口, 等于 AI 替人做了决定。
所以这里只做一件事——记一张"待确认卡片"(ai_pending_action, status=0),
用户在前端卡片上点"确认执行", 才由确认接口交给 action_executor 真正去调 SpringBoot。
好处: AI 不会自作主张落库; 卡片存在数据库里, 刷新页面、重启服务之后还在, 随时能点。

每个工具固定三步(6 个写法完全一样, 看一个就懂):
1. 先查详情, 把单号、明细条数、金额拼成一句人话, 放在卡片上给用户核对。
   查询用的是当前登录用户的 token, 谁能操作哪些单子由 SpringBoot 的数据权限统一管;
2. create_pending_action(...) 落一条 status=0 的记录, 拿到 action_id(卡片的身份证);
3. get_stream_writer() 往前端推一个 confirm 事件(前端据此弹卡片), 然后返回 JSON 告诉模型
   "还没执行, 必须等用户点确认", 免得模型张嘴就说"已提交""已发布"。

action_code 只有下面 6 个, 与建表 SQL 的列注释、前端 confirm 事件的 action、
步骤 18 的执行器完全一致, 禁止新增或改名:
submit_purchase_requirement 提交采购申请 / convert_requirement_to_inquiry 申请转询价 /
publish_inquiry 发布询价 / award_inquiry 询价定标 /
convert_inquiry_to_order 询价转订单 / submit_purchase_order 提交采购订单

说明: 工具执行 write 的真正时机不在这里, 所以这些工具即使被反复调用,
业务表也不会变; 变动的只有 ai_pending_action 里的卡片记录。
"""
import json  # 标准库: 把给模型看的结果拼成 JSON 字符串
from datetime import datetime  # 标准库: 校验报价截止时间必须晚于当前时间

from langchain.tools import tool  # 第三方: 把普通函数包成模型能看懂的"工具"(带名字、说明、参数表)
from langgraph.config import get_stream_writer  # 第三方: 在图里往前端推自定义事件(确认卡片就靠它)

from agent.context import get_session_id, get_user_id  # 项目内: 从请求上下文取会话ID和用户ID
from agent.session_store import create_pending_action  # 项目内: 往待确认动作表落一条记录
from agent.tools.base import call_java  # 项目内: 代当前用户调 SpringBoot(这里只调查询接口)
from core.exceptions import ApiError  # 项目内: 业务异常(消息就是给模型和用户看的中文)


@tool(parse_docstring=True)  # 注册成模型能调用的工具: 名字取函数名, 说明取下面的 docstring
async def submit_purchase_requirement(requirementId: int) -> str:  # 只收一个参数: 申请的数字ID
    """提交采购申请审批(草稿 -> 待审批), 生成一张确认卡片, 用户点确认后才真正提交

    什么时候用:
    - 用户说"把采购申请 PR2026xxxx 提交审批""这张申请帮我提上去"时用;
    - 只有申请单号、没有数字ID时, 先用 query_purchase_requirements 按单号查出 requirementId;
    - 这张申请必须还是草稿状态才能提交, 已经是待审批/已通过/已转询价的, 工具会直接报错, 不要硬提交。

    重要: 工具只生成待确认卡片, 业务数据没有任何变化。
    回答时必须告诉用户"请在下方卡片上点确认执行", 不允许说"已提交""已完成"。

    Args:
        requirementId: 采购申请的数字ID(不是 PR 开头的单号); 只有单号时先用 query_purchase_requirements 查ID。
    """
    data = await call_java("GET", f"/srm/purchaseRequirement/selectRequirementById/{requirementId}")  # 先查详情: 拼摘要要单号和明细条数
    requirement = data.get("data") or {}  # 详情本体; 万一后端没给 data, 用空字典兜住, 后面不会空指针
    if requirement.get("status") != "DRAFT":  # 只有草稿能提交, 其余状态提交必然被后端驳回, 提前拦住别生成废卡片
        raise ApiError(f"只有草稿状态的采购申请能提交审批, 这张单现在是 {requirement.get('status')}")
    items = requirement.get("items") or []  # 明细行; 列表为 null 时兜成空列表, 后面的 len 就不会报错
    requirement_no = requirement.get("requirementNo")  # 申请单号: 卡片标题和摘要都要用
    amount = float(requirement.get("totalAmount") or 0)  # 预估金额; 没填就当 0, 免得格式化成字符串报错
    card_title = f"提交采购申请 {requirement_no}"  # 卡片标题: 一句话说清是什么动作
    # 卡片上的说明: 用户看一眼就知道会影响什么(共几行明细、多少钱、提交后到哪个状态)
    summary = f"提交后采购申请 {requirement_no} 进入待审批, 共 {len(items)} 条明细, 预估金额 {amount:,.2f} 元; 审批通过前不能转询价"
    params = {"requirementId": requirementId}  # 执行参数: 用户确认后原样交给执行器
    user_id = get_user_id()  # 当前用户ID: 卡片要记归属, 确认时只认自己的
    session_id = get_session_id()  # 当前会话ID: 刷新后按会话把卡片找回来
    if not user_id or not session_id:  # 不是从对话接口进来的(比如脚本忘了设上下文), 卡片会变成孤儿
        raise ApiError("缺少会话上下文, 请从 AI 助手页面发起对话后再试")
    action_id = create_pending_action(  # 落卡片: 只写 ai_pending_action, 不动任何业务表
        session_id, user_id, "submit_purchase_requirement", card_title, summary, params,
    )
    try:  # 前端在听才能推卡片; 单独跑自检脚本时没有推送通道
        get_stream_writer()({  # 推 confirm 事件: 前端收到就渲染一张确认卡片
            "type": "confirm",  # 事件类型: 前端按它区分是不是确认卡片
            "actionId": action_id,  # 卡片ID: 点确认时前端原样带回
            "action": "submit_purchase_requirement",  # 动作编号: 确认后执行哪个写操作
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数: 卡片上会展示成参数表
        })
    except (RuntimeError, KeyError):  # 图外跑(自检脚本)没有推送通道: langgraph 找不到运行时对象会抛这两种, 跳过就好, 卡片已经落库
        pass
    return json.dumps(  # 告诉模型: 只是待确认, 别把话说成已经做完了
        {
            "status": "pending_confirmation",  # 状态: 待用户确认
            "actionId": action_id,  # 卡片ID
            "action": "submit_purchase_requirement",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
            "message": f"已生成待确认操作 #{action_id}, 用户还没点确认, 业务数据没有任何变化; "
                       "回答里只能请用户点击下方卡片上的「确认执行」, 不要说「已提交」",
        },
        ensure_ascii=False,
    )


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def convert_requirement_to_inquiry(
    requirementId: int,  # 来源采购申请的数字ID
    title: str,  # 询价标题: 会显示在询价单上, 不能为空
    deadline: str,  # 报价截止时间: yyyy-MM-dd HH:mm:ss, 必须晚于当前时间
) -> str:  # 工具返回 JSON 字符串
    """把采购申请转成询价单草稿(整单转一次), 生成一张确认卡片, 用户点确认后才真正转换

    什么时候用:
    - 用户说"把采购申请 PR2026xxxx 转成询价""这张申请发起询价"时用;
    - 只有申请单号、没有数字ID时, 先用 query_purchase_requirements 按单号查出 requirementId;
    - 申请必须是已通过(审批通过且没转过询价)状态; 用户没说标题或截止时间时先反问,
      不要自己编一个标题, 也不要编截止时间。

    业务红线:
    - 截止时间格式必须是 yyyy-MM-dd HH:mm:ss, 而且必须晚于当前时间, 否则工具直接报错;
    - 转换出来的是草稿, 还要再发布才进入报价中; 一张申请只能整单转一次, 转过就不能再转。

    重要: 工具只生成待确认卡片, 业务数据没有任何变化。
    回答时必须告诉用户"请在下方卡片上点确认执行", 不允许说"已生成询价单"。

    Args:
        requirementId: 来源采购申请的数字ID(不是 PR 开头的单号)。
        title: 询价标题, 如 "办公用品采购询价", 不能为空。
        deadline: 报价截止时间, 格式 yyyy-MM-dd HH:mm:ss, 如 "2026-12-10 18:00:00", 必须晚于当前时间。
    """
    if not title.strip():  # 后端要求标题必填, 空标题执行时一定失败, 提前拦住
        raise ApiError("询价标题不能为空, 请先告诉用户要输入什么标题")
    try:  # 按约定格式解析截止时间, 解析不了就是用户/模型给错了
        deadline_time = datetime.strptime(deadline, "%Y-%m-%d %H:%M:%S")
    except ValueError:  # 格式不对: 告诉模型该写成什么样, 便于它追问用户
        raise ApiError("报价截止时间格式不对, 要写成 2026-12-10 18:00:00 这种")
    if deadline_time <= datetime.now():  # 后端要求"必须晚于当前时间", 提前拦住明显过期的日期
        raise ApiError("报价截止时间必须晚于当前时间, 请让用户重新给一个时间")
    data = await call_java("GET", f"/srm/purchaseRequirement/selectRequirementById/{requirementId}")  # 查申请详情: 单号、明细条数、状态
    requirement = data.get("data") or {}  # 详情本体
    if requirement.get("status") != "APPROVED":  # 只有已通过的申请能转询价(草稿/待审批/已转询价都不行)
        raise ApiError(f"只有审批通过的采购申请能转询价, 这张单现在是 {requirement.get('status')}")
    items = requirement.get("items") or []  # 明细行: 转过去会一条条复制成询价明细
    requirement_no = requirement.get("requirementNo")  # 来源申请单号: 让用户确认没转错单
    card_title = f"申请转询价 {requirement_no}"  # 卡片标题
    # 卡片说明: 说清由哪张申请生成、标题是什么、截止到什么时候、生成后还只是草稿
    summary = f"由采购申请 {requirement_no} 生成询价草稿「{title}」, 共 {len(items)} 条明细, 报价截止 {deadline}; 生成后还是草稿, 要再发布才进入报价中"
    params = {"requirementId": requirementId, "title": title, "deadline": deadline}  # 执行参数: 三个都要传给后端
    user_id = get_user_id()  # 当前用户ID
    session_id = get_session_id()  # 当前会话ID
    if not user_id or not session_id:  # 上下文缺失时卡片会没有归属, 直接报错
        raise ApiError("缺少会话上下文, 请从 AI 助手页面发起对话后再试")
    action_id = create_pending_action(  # 落卡片
        session_id, user_id, "convert_requirement_to_inquiry", card_title, summary, params,
    )
    try:  # 前端在听才推卡片
        get_stream_writer()({  # 推 confirm 事件
            "type": "confirm",  # 事件类型
            "actionId": action_id,  # 卡片ID
            "action": "convert_requirement_to_inquiry",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
        })
    except (RuntimeError, KeyError):  # 图外跑没有推送通道(两种异常含义一样), 跳过
        pass
    return json.dumps(  # 告诉模型: 待确认, 别说过头
        {
            "status": "pending_confirmation",  # 状态: 待用户确认
            "actionId": action_id,  # 卡片ID
            "action": "convert_requirement_to_inquiry",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
            "message": f"已生成待确认操作 #{action_id}, 用户还没点确认, 业务数据没有任何变化; "
                       "回答里只能请用户点击下方卡片上的「确认执行」, 不要说「已生成询价单」",
        },
        ensure_ascii=False,
    )


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def publish_inquiry(inquiryId: int) -> str:  # 只收一个参数: 询价的数字ID
    """发布询价单(草稿 -> 报价中), 生成一张确认卡片, 用户点确认后才真正发布

    什么时候用:
    - 用户说"把这张询价发布了吧""让供应商开始报价"时用;
    - 只有询价单号、没有数字ID时, 先用 query_inquiries 按单号查出 inquiryId;
    - 这张询价必须还是草稿状态; 已经是报价中/已截止/已定标等的, 工具直接报错, 不要重复发布。

    业务红线:
    - 发布时后端还会校验: 必须有明细、必须已邀请供应商、邀请不足 2 家要填过原因、
      报价截止时间不能已过; 这些条件不满足会在确认执行时返回中文原因;
    - 发布后进入报价中, 供应商就能看到并报价了, 所以卡片上会把截止时间写清楚给用户核对。

    重要: 工具只生成待确认卡片, 业务数据没有任何变化。
    回答时必须告诉用户"请在下方卡片上点确认执行", 不允许说"已发布"。

    Args:
        inquiryId: 询价单的数字ID(不是 RFQ/XJ 开头的单号); 只有单号时先用 query_inquiries 查ID。
    """
    data = await call_java("GET", f"/srm/inquiry/selectInquiryById/{inquiryId}")  # 查询价详情: 单号、状态、明细、截止时间
    inquiry = data.get("data") or {}  # 详情本体
    if inquiry.get("status") != "DRAFT":  # 只有草稿能发布, 其余状态发布必然被后端驳回
        raise ApiError(f"只有草稿状态的询价单能发布, 这张单现在是 {inquiry.get('status')}")
    items = inquiry.get("items") or []  # 明细行: 空明细发布会被后端拦住, 卡片上先把条数亮出来
    inquiry_no = inquiry.get("inquiryNo")  # 询价单号: 卡片标题和摘要都要用
    deadline = inquiry.get("deadline")  # 报价截止时间: 发布后供应商按它报价, 必须让用户确认清楚
    card_title = f"发布询价单 {inquiry_no}"  # 卡片标题
    # 卡片说明: 说清发布后到哪个状态、几行明细、截止何时, 并提醒系统还会校验邀请供应商
    summary = f"发布后询价单 {inquiry_no} 进入报价中, 共 {len(items)} 条明细, 报价截止 {deadline}, 供应商可以开始报价; 后端还会校验已邀请供应商是否满足要求"
    params = {"inquiryId": inquiryId}  # 执行参数: 发布只需要询价ID
    user_id = get_user_id()  # 当前用户ID
    session_id = get_session_id()  # 当前会话ID
    if not user_id or not session_id:  # 上下文缺失时卡片会没有归属
        raise ApiError("缺少会话上下文, 请从 AI 助手页面发起对话后再试")
    action_id = create_pending_action(  # 落卡片
        session_id, user_id, "publish_inquiry", card_title, summary, params,
    )
    try:  # 前端在听才推卡片
        get_stream_writer()({  # 推 confirm 事件
            "type": "confirm",  # 事件类型
            "actionId": action_id,  # 卡片ID
            "action": "publish_inquiry",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
        })
    except (RuntimeError, KeyError):  # 图外跑没有推送通道(两种异常含义一样), 跳过
        pass
    return json.dumps(  # 告诉模型: 待确认, 别说过头
        {
            "status": "pending_confirmation",  # 状态: 待用户确认
            "actionId": action_id,  # 卡片ID
            "action": "publish_inquiry",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
            "message": f"已生成待确认操作 #{action_id}, 用户还没点确认, 业务数据没有任何变化; "
                       "回答里只能请用户点击下方卡片上的「确认执行」, 不要说「已发布」",
        },
        ensure_ascii=False,
    )


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def award_inquiry(
    inquiryId: int,  # 询价单的数字ID
    supplierId: int,  # 中标供应商的数字ID
    reason: str,  # 定标理由: 必须写, 定标结果要能复盘
) -> str:  # 工具返回 JSON 字符串
    """询价定标: 整单选定一家中标供应商(已截止 -> 已定标), 生成一张确认卡片, 用户点确认后才真正定标

    什么时候用:
    - 用户说"把这张询价定给某某家""按比价结果定标"时用; 建议先用 get_quotation_comparison 看清排名;
    - 只有询价单号时先用 query_inquiries 查 inquiryId; 只有供应商名称时先用 query_suppliers 查 supplierId,
      不要自己编ID;
    - 询价必须已截止才能定标(草稿/报价中/流标/关闭都不行), 工具会提前拦住。

    业务红线:
    - 定标理由必填, 用户没说理由时先反问用户, 不要自己编一个理由;
    - 中标的供应商必须参与了这张询价单的报价, 没报价的供应商工具会直接报错;
    - 定标后进入已定标, 接着就能转订单, 所以卡片上会把供应商和报价总额亮出来给用户核对。

    重要: 工具只生成待确认卡片, 业务数据没有任何变化。
    回答时必须告诉用户"请在下方卡片上点确认执行", 不允许说"已定标"。

    Args:
        inquiryId: 询价单的数字ID(不是单号); 只有单号时先用 query_inquiries 查ID。
        supplierId: 中标供应商的数字ID; 只有供应商名称或编码时先用 query_suppliers 查ID。
        reason: 定标理由, 如 "价格最低且交期满足要求", 不能为空。
    """
    if not reason.strip():  # 后端要求定标理由必填, 空理由执行时一定失败
        raise ApiError("定标理由不能为空, 请先问用户为什么选这家供应商")
    data = await call_java("GET", f"/srm/inquiry/selectInquiryById/{inquiryId}")  # 查询价详情: 单号、状态
    inquiry = data.get("data") or {}  # 详情本体
    if inquiry.get("status") != "CLOSED_QUOTE":  # 只有已截止能定标, 其他状态定标会被后端驳回
        raise ApiError(f"只有已截止状态的询价单能定标, 这张单现在是 {inquiry.get('status')}")
    quotation_data = await call_java("GET", f"/srm/quotation/selectQuotationList/{inquiryId}")  # 查这张询价的全部报价: 用来核对供应商确实报了价
    quotations = quotation_data.get("data") or []  # 报价列表; 没报价时是空列表
    quotation = next((item for item in quotations if item.get("supplierId") == supplierId), None)  # 找到这家供应商的报价单
    if quotation is None:  # 没参与报价就定标, 后端一定会拒绝, 这里提前拦住
        raise ApiError(f"供应商 {supplierId} 没有参与这张询价单的报价, 不能定标")
    supplier_name = quotation.get("supplierName") or f"供应商{supplierId}"  # 供应商名称: 取报价快照, 没有就给个兜底名
    amount = float(quotation.get("totalAmount") or 0)  # 这家供应商的报价总额(含税), 为空按 0 算
    inquiry_no = inquiry.get("inquiryNo")  # 询价单号
    card_title = f"询价定标 {inquiry_no} → {supplier_name}"  # 卡片标题: 一眼看出定给谁
    # 卡片说明: 说清定给谁、金额多少、理由是什么、定标后能干什么
    summary = f"把询价单 {inquiry_no} 定标给 {supplier_name}(报价总额 {amount:,.2f} 元), 理由: {reason}; 定标后进入已定标, 可以转订单"
    params = {"inquiryId": inquiryId, "supplierId": supplierId, "reason": reason}  # 执行参数: 三个都要传给后端
    user_id = get_user_id()  # 当前用户ID
    session_id = get_session_id()  # 当前会话ID
    if not user_id or not session_id:  # 上下文缺失时卡片会没有归属
        raise ApiError("缺少会话上下文, 请从 AI 助手页面发起对话后再试")
    action_id = create_pending_action(  # 落卡片
        session_id, user_id, "award_inquiry", card_title, summary, params,
    )
    try:  # 前端在听才推卡片
        get_stream_writer()({  # 推 confirm 事件
            "type": "confirm",  # 事件类型
            "actionId": action_id,  # 卡片ID
            "action": "award_inquiry",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
        })
    except (RuntimeError, KeyError):  # 图外跑没有推送通道(两种异常含义一样), 跳过
        pass
    return json.dumps(  # 告诉模型: 待确认, 别说过头
        {
            "status": "pending_confirmation",  # 状态: 待用户确认
            "actionId": action_id,  # 卡片ID
            "action": "award_inquiry",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
            "message": f"已生成待确认操作 #{action_id}, 用户还没点确认, 业务数据没有任何变化; "
                       "回答里只能请用户点击下方卡片上的「确认执行」, 不要说「已定标」",
        },
        ensure_ascii=False,
    )


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def convert_inquiry_to_order(inquiryId: int) -> str:  # 只收一个参数: 询价的数字ID
    """由已定标的询价单生成订单草稿, 生成一张确认卡片, 用户点确认后才真正生成

    什么时候用:
    - 用户说"把这张已定标的询价下单吧""根据中标结果生成采购订单"时用;
    - 只有询价单号、没有数字ID时, 先用 query_inquiries 按单号查出 inquiryId;
    - 询价必须已定标(AWARDED)才能转订单, 草稿/报价中/已截止都不行, 工具会提前拦住。

    业务红线:
    - 一张询价单只能生成一份订单, 已经生成过的再转会被后端拒绝, 不要反复生成;
    - 生成出来的是订单草稿, 还要再提交审批; 供应商、金额、明细都从中标报价带出。

    重要: 工具只生成待确认卡片, 业务数据没有任何变化。
    回答时必须告诉用户"请在下方卡片上点确认执行", 不允许说"已生成订单"。

    Args:
        inquiryId: 询价单的数字ID(不是单号); 只有单号时先用 query_inquiries 查ID。
    """
    data = await call_java("GET", f"/srm/inquiry/selectInquiryById/{inquiryId}")  # 查询价详情: 状态、中标供应商、中标金额
    inquiry = data.get("data") or {}  # 详情本体
    if inquiry.get("status") != "AWARDED":  # 只有已定标能转订单, 其他状态后端会拒绝
        raise ApiError(f"只有已定标状态的询价单能转订单, 这张单现在是 {inquiry.get('status')}")
    inquiry_no = inquiry.get("inquiryNo")  # 询价单号
    supplier_name = inquiry.get("awardSupplierName") or "中标供应商"  # 中标供应商快照, 定标时写进来的
    amount = float(inquiry.get("awardTotalAmount") or 0)  # 中标金额(含税), 会变成订单金额
    card_title = f"询价转订单 {inquiry_no}"  # 卡片标题
    # 卡片说明: 说清由哪张询价生成、给谁、多少钱, 提醒一询价一订单、生成后还要提交审批
    summary = f"由已定标询价单 {inquiry_no} 生成订单草稿: 供应商 {supplier_name}, 中标金额 {amount:,.2f} 元; 一张询价只能生成一份订单, 生成后还要提交审批"
    params = {"inquiryId": inquiryId}  # 执行参数: 转订单只需要来源询价ID
    user_id = get_user_id()  # 当前用户ID
    session_id = get_session_id()  # 当前会话ID
    if not user_id or not session_id:  # 上下文缺失时卡片会没有归属
        raise ApiError("缺少会话上下文, 请从 AI 助手页面发起对话后再试")
    action_id = create_pending_action(  # 落卡片
        session_id, user_id, "convert_inquiry_to_order", card_title, summary, params,
    )
    try:  # 前端在听才推卡片
        get_stream_writer()({  # 推 confirm 事件
            "type": "confirm",  # 事件类型
            "actionId": action_id,  # 卡片ID
            "action": "convert_inquiry_to_order",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
        })
    except (RuntimeError, KeyError):  # 图外跑没有推送通道(两种异常含义一样), 跳过
        pass
    return json.dumps(  # 告诉模型: 待确认, 别说过头
        {
            "status": "pending_confirmation",  # 状态: 待用户确认
            "actionId": action_id,  # 卡片ID
            "action": "convert_inquiry_to_order",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
            "message": f"已生成待确认操作 #{action_id}, 用户还没点确认, 业务数据没有任何变化; "
                       "回答里只能请用户点击下方卡片上的「确认执行」, 不要说「已生成订单」",
        },
        ensure_ascii=False,
    )


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def submit_purchase_order(purchaseOrderId: int) -> str:  # 只收一个参数: 订单的数字ID
    """提交采购订单审批(草稿 -> 待审批), 生成一张确认卡片, 用户点确认后才真正提交

    什么时候用:
    - 用户说"把订单 PO2026xxxx 提交审批""这张单帮我提上去"时用;
    - 只有订单号、没有数字ID时, 先用 query_orders 按单号查出 purchaseOrderId;
    - 订单必须还是草稿状态; 已经待审批/待发货/已完成等的, 工具直接报错, 不要重复提交。

    业务红线:
    - 提交时后端还会校验: 供应商必须是合格状态、明细不能为空、只能提交本人负责的订单;
      这些条件不满足会在确认执行时返回中文原因。

    重要: 工具只生成待确认卡片, 业务数据没有任何变化。
    回答时必须告诉用户"请在下方卡片上点确认执行", 不允许说"已提交"。

    Args:
        purchaseOrderId: 采购订单的数字ID(不是 PO 开头的单号); 只有单号时先用 query_orders 查ID。
    """
    data = await call_java("GET", f"/srm/order/selectOrderById/{purchaseOrderId}")  # 查订单详情: 单号、供应商、金额、状态
    order = data.get("data") or {}  # 详情本体
    if order.get("status") != "DRAFT":  # 只有草稿能提交审批, 其他状态后端会拒绝
        raise ApiError(f"只有草稿状态的采购订单能提交审批, 这张单现在是 {order.get('status')}")
    order_no = order.get("orderNo")  # 订单号
    supplier_name = order.get("supplierName") or "未知供应商"  # 供应商名称快照
    amount = float(order.get("amount") or 0)  # 订单含税总金额
    card_title = f"提交采购订单 {order_no}"  # 卡片标题
    # 卡片说明: 说清提交后到哪个状态、供应商是谁、金额多少
    summary = f"提交后采购订单 {order_no} 进入待审批, 供应商 {supplier_name}, 订单金额 {amount:,.2f} 元"
    params = {"purchaseOrderId": purchaseOrderId}  # 执行参数: 提交只需要订单ID
    user_id = get_user_id()  # 当前用户ID
    session_id = get_session_id()  # 当前会话ID
    if not user_id or not session_id:  # 上下文缺失时卡片会没有归属
        raise ApiError("缺少会话上下文, 请从 AI 助手页面发起对话后再试")
    action_id = create_pending_action(  # 落卡片
        session_id, user_id, "submit_purchase_order", card_title, summary, params,
    )
    try:  # 前端在听才推卡片
        get_stream_writer()({  # 推 confirm 事件
            "type": "confirm",  # 事件类型
            "actionId": action_id,  # 卡片ID
            "action": "submit_purchase_order",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
        })
    except (RuntimeError, KeyError):  # 图外跑没有推送通道(两种异常含义一样), 跳过
        pass
    return json.dumps(  # 告诉模型: 待确认, 别说过头
        {
            "status": "pending_confirmation",  # 状态: 待用户确认
            "actionId": action_id,  # 卡片ID
            "action": "submit_purchase_order",  # 动作编号
            "title": card_title,  # 卡片标题
            "summary": summary,  # 一句话影响说明
            "params": params,  # 执行参数
            "message": f"已生成待确认操作 #{action_id}, 用户还没点确认, 业务数据没有任何变化; "
                       "回答里只能请用户点击下方卡片上的「确认执行」, 不要说「已提交」",
        },
        ensure_ascii=False,
    )


# 流程办理专家挂哪几个工具: 图那边直接 import 这个列表挂上去, 不用再回头改本文件
ACTION_TOOLS = [
    submit_purchase_requirement,  # 提交采购申请(只落待确认卡片)
    convert_requirement_to_inquiry,  # 申请转询价(只落待确认卡片)
    publish_inquiry,  # 发布询价(只落待确认卡片)
    award_inquiry,  # 询价定标(只落待确认卡片)
    convert_inquiry_to_order,  # 询价转订单(只落待确认卡片)
    submit_purchase_order,  # 提交采购订单(只落待确认卡片)
]
