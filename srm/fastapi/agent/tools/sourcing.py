"""
寻源询价专家(sourcing)的只读工具: 查采购申请、查询价、查报价、查比价

这个文件只干一件事: 把 SpringBoot 现有的 /srm/** 查询接口, 包装成模型能自己调用的工具。
6 个工具全是"只看不改": 查列表、查详情、看比价, 一条业务数据都不会动。
真正会改数据的动作在 tools/action.py 里, 而且那边也只是先落一条待确认记录, 等用户点确认才执行。

为什么工具里不写 SQL:
工具带的是当前登录用户的 token, 调的就是前端页面在调的同一批接口,
谁能看到哪些单子由 SpringBoot 的数据权限统一管, 和手工操作完全一致, 不会绕过权限。

返回什么:
列表接口是 {total, rows}, 详情接口是 {code, msg, data}; 工具统一返回 JSON 字符串(见 base.py),
超过 4000 字会被 to_text 自动截断并注明"已截断", 免得撑爆模型的上下文。
"""
from langchain.tools import tool  # 第三方: 把普通函数包成模型能看懂的"工具"(带名字、说明、参数表)

from agent.tools.base import call_java, to_text  # 项目内: 代当前用户调 SpringBoot + 结果转字符串并截断

# 采购申请状态: 后端存英文码, 用户和模型常说中文, 进工具时统一翻成英文码(见 PurchaseRequirement.status 注释)
REQUIREMENT_STATUS = {
    "草稿": "DRAFT",  # 草稿: 还没提交审批
    "待审批": "PENDING",  # 待审批: 已提交, 等审批人处理
    "已通过": "APPROVED",  # 已通过: 审批过了, 可以转询价
    "已转询价": "CONVERTED",  # 已转询价: 已经生成过询价单, 别重复转
}

# 询价单状态: 同上, 中英两种写法都收; 翻不到就原样传下去, 让后端自己报错, 比瞎猜一个状态更安全
INQUIRY_STATUS = {
    "草稿": "DRAFT",  # 草稿: 还没发布, 明细和受邀供应商还能改
    "报价中": "QUOTING",  # 报价中: 已发布, 等供应商报价
    "已截止": "CLOSED_QUOTE",  # 已截止: 不能再报价, 可以定标
    "已定标": "AWARDED",  # 已定标: 已选出中标供应商, 可以转订单
    "已流标": "FAILED",  # 已流标: 报价不足等原因作废
    "已关闭": "CANCELLED",  # 已关闭: 采购员人为关掉的
}


@tool(parse_docstring=True)  # 注册成模型能调用的工具: 名字取函数名, 说明取下面的 docstring
async def query_purchase_requirements(
    requirementNo: str | None = None,  # 申请单号: 模糊匹配, 不传就查全部
    applyDept: str | None = None,  # 申请部门: 模糊匹配, 不传就不限部门
    status: str | None = None,  # 状态: 中文英文都行, 进来先翻成后端认的英文码
    createTimeFrom: str | None = None,  # 创建时间起: yyyy-MM-dd, 不传就不限开始时间
    createTimeTo: str | None = None,  # 创建时间止: yyyy-MM-dd, 不传就不限结束时间
    pageNum: int = 1,  # 第几页: 从 1 开始
    pageSize: int = 20,  # 每页条数: 默认 20, 调太大会把模型的上下文撑爆
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """查采购申请列表(只有单头信息, 不含明细行)

    什么时候用:
    - 用户问"有哪些采购申请""待审批的申请""上个月提的申请"这类列表问题时用;
    - 用户只给了申请单号、而后续操作(比如转询价)要数字ID时, 先用它按单号查出 requirementId;
    - 要看明细行、金额构成、审批意见, 它不给, 换 get_purchase_requirement。

    查不到就如实说没查到, 不要编造申请单号。
    默认只给前 20 条, 用户嫌少就把 pageSize 调大。

    Args:
        requirementNo: 申请单号, 支持模糊匹配, 如 "PR2026"。
        applyDept: 申请部门, 支持模糊匹配, 如 "采购部"。
        status: 状态, 可传英文码 DRAFT/PENDING/APPROVED/CONVERTED, 也可传中文 草稿/待审批/已通过/已转询价。
        createTimeFrom: 创建时间起, 格式 yyyy-MM-dd, 如 "2026-01-01"。
        createTimeTo: 创建时间止, 格式 yyyy-MM-dd, 如 "2026-12-31"。
        pageNum: 第几页, 默认 1。
        pageSize: 每页多少条, 默认 20, 要一次看全可调到 50。
    """
    if status:  # 用户/模型可能说"待审批", 后端只认 PENDING, 这里先翻一道
        status = REQUIREMENT_STATUS.get(status, status)  # 翻不到就原样透传, 让后端返回"查不到"这类中文提示
    data = await call_java(  # 调前端同一个列表接口, 值还是 None 的参数 httpx 会自动丢掉, 不用逐个判断
        "GET",  # 查询类接口用 GET
        "/srm/purchaseRequirement/selectRequirementList",  # 采购申请列表接口
        requirementNo=requirementNo,  # 申请单号: 原样透传
        applyDept=applyDept,  # 申请部门: 原样透传
        status=status,  # 状态: 上面已经翻成英文码
        createTimeFrom=createTimeFrom,  # 创建时间起: 原样透传
        createTimeTo=createTimeTo,  # 创建时间止: 原样透传
        pageNum=pageNum,  # 页码: 原样透传
        pageSize=pageSize,  # 每页条数: 原样透传
    )
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def get_purchase_requirement(requirementId: int) -> str:  # 只收一个参数: 申请的数字ID
    """查一条采购申请的详情: 明细行、预估总金额、审批状态与意见、采购员

    什么时候用:
    - 用户给了申请单号, 想知道里面到底要买什么、多少钱、审批到哪一步;
    - 准备把申请转询价前, 先看一眼明细是否齐全;
    - 只有单号没有ID时, 先用 query_purchase_requirements 按单号查出 requirementId。

    申请不存在时会直接报错(后端的中文原因), 不要自己编一个申请出来。

    Args:
        requirementId: 采购申请的数字ID(不是 PR 开头的单号)。
    """
    data = await call_java("GET", f"/srm/purchaseRequirement/selectRequirementById/{requirementId}")  # ID 拼在路径里
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def query_inquiries(
    inquiryNo: str | None = None,  # 询价单号: 模糊匹配, 不传就查全部
    title: str | None = None,  # 询价标题: 模糊匹配, 按标题找单子时用
    status: str | None = None,  # 状态: 中文英文都行, 进来先翻成后端认的英文码
    createTimeFrom: str | None = None,  # 创建时间起: yyyy-MM-dd, 不传就不限开始时间
    createTimeTo: str | None = None,  # 创建时间止: yyyy-MM-dd, 不传就不限结束时间
    pageNum: int = 1,  # 第几页: 从 1 开始
    pageSize: int = 20,  # 每页条数: 默认 20, 调太大会把模型的上下文撑爆
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """查询价单列表(单头信息 + 明细条数, 不含明细行和报价)

    什么时候用:
    - 用户问"有哪些询价单""还在报价中的有哪些""最近定标了哪几单"时用;
    - 用户说"对比一下 XJ2026xxxx 的报价""把这张询价定标", 先用它把单号换成 inquiryId;
    - 列表里的 itemCount 是明细条数, 要看明细换 get_inquiry, 要比价换 get_quotation_comparison。

    查不到就如实说没查到, 不要编造询价单号。
    默认只给前 20 条, 要更多把 pageSize 调大。

    Args:
        inquiryNo: 询价单号, 支持模糊匹配, 如 "RFQ2026"。
        title: 询价标题, 支持模糊匹配, 如 "办公用品"。
        status: 状态, 可传英文码 DRAFT/QUOTING/CLOSED_QUOTE/AWARDED/FAILED/CANCELLED, 也可传中文 草稿/报价中/已截止/已定标/已流标/已关闭。
        createTimeFrom: 创建时间起, 格式 yyyy-MM-dd。
        createTimeTo: 创建时间止, 格式 yyyy-MM-dd。
        pageNum: 第几页, 默认 1。
        pageSize: 每页多少条, 默认 20, 要一次看全可调到 50。
    """
    if status:  # 用户/模型可能说"报价中", 后端只认 QUOTING, 这里先翻一道
        status = INQUIRY_STATUS.get(status, status)  # 翻不到就原样透传, 让后端返回中文错误
    data = await call_java(  # 调前端同一个列表接口, 值为 None 的参数由 httpx 自动丢掉
        "GET",  # 查询类接口用 GET
        "/srm/inquiry/selectInquiryList",  # 询价单列表接口
        inquiryNo=inquiryNo,  # 询价单号: 原样透传
        title=title,  # 询价标题: 原样透传
        status=status,  # 状态: 上面已经翻成英文码
        createTimeFrom=createTimeFrom,  # 创建时间起: 原样透传
        createTimeTo=createTimeTo,  # 创建时间止: 原样透传
        pageNum=pageNum,  # 页码: 原样透传
        pageSize=pageSize,  # 每页条数: 原样透传
    )
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def get_inquiry(inquiryId: int) -> str:  # 只收一个参数: 询价的数字ID
    """查一张询价单的详情: 明细行、来源申请单号、报价截止时间、定标结果(中标供应商/金额/理由)

    什么时候用:
    - 用户想知道这张询价单要买什么、什么时候截止报价、最后定给了谁;
    - 判断这张询价现在能不能发布、能不能定标、能不能转订单之前, 先用它看状态。

    询价不存在时会直接报错(后端的中文原因), 不要自己编。

    Args:
        inquiryId: 询价单的数字ID(不是 RFQ/XJ 开头的单号); 只有单号时先用 query_inquiries 查ID。
    """
    data = await call_java("GET", f"/srm/inquiry/selectInquiryById/{inquiryId}")  # ID 拼在路径里
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def get_quotation_comparison(inquiryId: int) -> str:  # 只收一个参数: 询价的数字ID
    """查一张询价单的比价结果: 供应商综合得分排名 + 每个物料的横向报价对比

    什么时候用:
    - 用户要"比一比各家的报价""推荐一家中标供应商""谁家最便宜/交期最快"时, 优先用它;
    - 返回的 suppliers 按综合得分(价格分 + 交期分)排好名, rank 越小越靠前;
      items 是物料逐行对比, 每行带本行最低价(lowestPrice)和最快交期(fastestDays)是哪家;
    - 只想看某一家供应商的原始报价明细, 换 query_quotations, 那个更细但没排名。

    推荐中标时把得分、金额、交期一起说清楚, 不要只报一个"最便宜";
    如果这张询价还没有供应商报价, 如实说明"暂无报价", 不要编。

    Args:
        inquiryId: 询价单的数字ID(不是单号); 只有单号时先用 query_inquiries 查ID。
    """
    data = await call_java("GET", f"/srm/quotation/selectComparison/{inquiryId}")  # 比价接口: 排名 + 横向对比
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def query_quotations(inquiryId: int) -> str:  # 只收一个参数: 询价的数字ID
    """查一张询价单下各供应商的原始报价单(每家的报价总额、付款条件、逐条明细的单价/税率/交期)

    什么时候用:
    - 用户问"某家供应商具体怎么报的""这家为什么便宜, 单价多少""税率和交期是多少"时用;
    - 要做"推荐中标供应商"这种横向对比, 别用它, 换 get_quotation_comparison, 那个直接给了排名和最低价标记。

    没有供应商报价时返回空列表, 如实说"暂无报价", 不要编。

    Args:
        inquiryId: 询价单的数字ID(不是单号); 只有单号时先用 query_inquiries 查ID。
    """
    data = await call_java("GET", f"/srm/quotation/selectQuotationList/{inquiryId}")  # 报价接口: 按供应商逐单返回
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


# 寻源询价专家挂哪几个工具: 图那边直接 import 这个列表挂上去, 不用再回头改本文件
SOURCING_TOOLS = [
    query_purchase_requirements,  # 查采购申请列表
    get_purchase_requirement,  # 查采购申请详情
    query_inquiries,  # 查询价单列表
    get_inquiry,  # 查询价单详情
    get_quotation_comparison,  # 查比价结果: 推荐中标供应商用这个
    query_quotations,  # 查各家的原始报价明细
]
