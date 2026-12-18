"""
履约交付专家(fulfillment)的只读工具: 查采购订单、查合同、查收货单、查还能收哪些订单

这个文件只干一件事: 把 SpringBoot 现有的 /srm/** 查询接口, 包装成模型能自己调用的工具。
6 个工具全是"只看不改": 查列表、查详情、看能收哪些单, 一条业务数据都不会动。
真正会改数据的动作在 tools/action.py 里, 而且那边也只是先落一条待确认记录, 等用户点确认才执行。

为什么工具里不写 SQL:
工具带的是当前登录用户的 token, 调的就是前端页面在调的同一批接口,
谁能看到哪些订单、合同、收货单由 SpringBoot 的数据权限统一管, 和手工操作完全一致, 不会绕过权限。

两个跟后端字段名有关的注意点:
1. 订单、合同的状态在后端存的是英文码(PENDING_AUDIT / SIGNING), 用户和模型常说中文,
   进工具时先用下面的字典翻一道, 翻不到就原样传下去, 让后端报中文错, 比瞎猜一个码安全。
2. 收货单没有状态字段(保存即生效), 所以 query_receipts 没有 status 参数,
   筛选只能按收货单号、订单号、到货日期来, 别给模型编一个"收货状态"出来。

返回什么:
列表接口是 {total, rows}, 详情接口是 {code, msg, data},"可收货订单"接口返回 {code, msg, data:[订单...]};
工具统一返回 JSON 字符串(见 base.py), 超过 4000 字会被 to_text 自动截断并注明"已截断", 免得撑爆模型的上下文。
"""
from langchain.tools import tool  # 第三方: 把普通函数包成模型能看懂的"工具"(带名字、说明、参数表)

from agent.tools.base import call_java, to_text  # 项目内: 代当前用户调 SpringBoot + 结果转字符串并截断

# 采购订单状态: 后端存英文码, 用户和模型常说中文, 进工具时统一翻成英文码(见 PurchaseOrder.status 注释)
ORDER_STATUS = {
    "草稿": "DRAFT",  # 草稿: 刚生成, 还能改明细和供应商
    "待审批": "PENDING_AUDIT",  # 待审批: 已提交, 等审批人处理(注意不是合同的 PENDING)
    "待发货": "APPROVED",  # 待发货: 审批通过, 等供应商发货, 这种单才能建收货
    "部分到货": "PARTIAL",  # 部分到货: 收了一部分, 还能继续收剩下的
    "已完成": "COMPLETED",  # 已完成: 明细全部收齐
    "已关闭": "CLOSED",  # 已关闭: 剩余数量不要了, 提前结单
    "已取消": "CANCELLED",  # 已取消: 草稿或待审批阶段被取消, 不会再执行
}

# 采购合同状态: 同上, 中英两种写法都收; 翻不到就原样传下去, 让后端自己报错
# 注意跟订单不是一套码: 合同的"审批中"是 PENDING, 合同没有"待发货", 别把两边混着用
CONTRACT_STATUS = {
    "草稿": "DRAFT",  # 草稿: 刚生成, 还能改条款
    "审批中": "PENDING",  # 审批中: 已提交待审(订单那边叫 PENDING_AUDIT, 别串)
    "待签署": "SIGNING",  # 待签署: 审批通过, 等双方签字盖章
    "已生效": "EFFECTIVE",  # 已生效: 签完了, 合同开始执行
    "已终止": "TERMINATED",  # 已终止: 生效后人为终止, 原因记在 terminateReason
    "已作废": "CANCELLED",  # 已作废: 草稿直接废掉, 没走完流程(跟"已终止"不是一回事)
}


@tool(parse_docstring=True)  # 注册成模型能调用的工具: 名字取函数名, 说明取下面的 docstring
async def query_orders(
    orderNo: str | None = None,  # 订单号: 模糊匹配, 不传就查全部
    status: str | None = None,  # 状态: 中文英文都行, 进来先翻成后端认的英文码
    supplierId: int | None = None,  # 供应商ID: 只看某一家时传, 不传就不限供应商
    pageNum: int = 1,  # 第几页: 从 1 开始
    pageSize: int = 20,  # 每页条数: 默认 20, 调太大会把模型的上下文撑爆
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """查采购订单列表(只有单头信息: 订单号、供应商、金额、状态、来源询价单号、合同号、采购员)

    什么时候用:
    - 用户问"有哪些订单""哪些单还没发货""某家供应商的订单"这类列表问题时用;
    - 用户只给了订单号、而后续查详情或提交审批要 purchaseOrderId 时, 先用它按单号查出数字ID;
    - 要看明细行、每行收了多少货, 换 get_order, 列表不带明细;
    - 用户问"哪些订单还能收货""能补收货的有哪几单", 别用它, 换 list_receivable_orders, 那个已经把不能收的过滤掉了。

    查不到就如实说没查到, 不要编造订单号。
    默认只给前 20 条, 用户嫌少就把 pageSize 调大。

    Args:
        orderNo: 订单号, 支持模糊匹配, 如 "PO2026"。
        status: 状态, 可传英文码 DRAFT/PENDING_AUDIT/APPROVED/PARTIAL/COMPLETED/CLOSED/CANCELLED, 也可传中文 草稿/待审批/待发货/部分到货/已完成/已关闭/已取消。
        supplierId: 供应商的数字ID; 只有名称或编码时先用 query_suppliers 查ID, 不要自己编。
        pageNum: 第几页, 默认 1。
        pageSize: 每页多少条, 默认 20, 要一次看全可调到 50。
    """
    if status:  # 用户/模型可能说"待发货", 后端只认 APPROVED, 这里先翻一道
        status = ORDER_STATUS.get(status, status)  # 翻不到就原样透传, 让后端返回中文错误
    data = await call_java(  # 调前端同一个列表接口, 值为 None 的参数 httpx 会自动丢掉
        "GET",  # 查询类接口用 GET
        "/srm/order/selectOrderList",  # 采购订单列表接口
        orderNo=orderNo,  # 订单号: 原样透传
        status=status,  # 状态: 上面已经翻成英文码
        supplierId=supplierId,  # 供应商ID: 原样透传, 不传就不限供应商
        pageNum=pageNum,  # 页码: 原样透传
        pageSize=pageSize,  # 每页条数: 原样透传
    )
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def get_order(purchaseOrderId: int) -> str:  # 只收一个参数: 订单的数字ID
    """查一张采购订单的详情: 供应商、金额、状态、来源询价单、合同号、交货地址、付款条件、审批意见、逐行明细

    什么时候用:
    - 用户想知道某张订单买了什么、每行订了多少、已经收了多少、还差多少;
      明细行里的 quantity 是订购数量, receivedQuantity 是累计收货数量, 两个一比就知道发没发齐;
    - 判断这张单现在能不能提交审批(必须还是草稿)、能不能建收货(必须是待发货或部分到货)之前, 先用它看状态;
    - 只有订单号没有ID时, 先用 query_orders 按单号查出 purchaseOrderId。

    订单不存在或 ID 传错时会直接报错(后端的中文原因), 不要自己编一张单出来。

    Args:
        purchaseOrderId: 采购订单的数字ID(不是 PO 开头的单号); 只有单号时先用 query_orders 查ID。
    """
    data = await call_java("GET", f"/srm/order/selectOrderById/{purchaseOrderId}")  # ID 拼在路径里
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def query_contracts(
    contractNo: str | None = None,  # 合同单号: 模糊匹配, 不传就查全部
    contractName: str | None = None,  # 合同名称: 模糊匹配, 按名字找合同时用
    status: str | None = None,  # 状态: 中文英文都行, 进来先翻成后端认的英文码
    pageNum: int = 1,  # 第几页: 从 1 开始
    pageSize: int = 20,  # 每页条数: 默认 20, 调太大会把模型的上下文撑爆
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """查采购合同列表(合同号、合同名称、供应商、金额、生效日期、到期日期、签署日期、状态)

    什么时候用:
    - 用户问"有哪些合同""哪些合同快到期了""某家供应商的合同"这类列表问题时用;
    - 用户只给了合同号、而后续查详情要 contractId 时, 先用它把单号换成数字ID;
    - 想知道付款条款、终止原因、合同文本在哪, 换 get_contract。

    返回只有单头, 合同本身没有明细表, 所以"合同里有哪些物料"这种问题查不到, 如实说明;
    查不到就如实说没查到, 不要编造合同号。

    Args:
        contractNo: 合同号, 支持模糊匹配, 如 "CT2026"。
        contractName: 合同名称, 支持模糊匹配, 如 "办公用品"。
        status: 状态, 可传英文码 DRAFT/PENDING/SIGNING/EFFECTIVE/TERMINATED/CANCELLED, 也可传中文 草稿/审批中/待签署/已生效/已终止/已作废。
        pageNum: 第几页, 默认 1。
        pageSize: 每页多少条, 默认 20, 要一次看全可调到 50。
    """
    if status:  # 用户/模型可能说"待签署", 后端只认 SIGNING, 这里先翻一道
        status = CONTRACT_STATUS.get(status, status)  # 翻不到就原样透传, 让后端返回中文错误
    data = await call_java(  # 调前端同一个列表接口, 值为 None 的参数 httpx 会自动丢掉
        "GET",  # 查询类接口用 GET
        "/srm/contract/selectContractList",  # 采购合同列表接口
        contractNo=contractNo,  # 合同号: 原样透传
        contractName=contractName,  # 合同名称: 原样透传
        status=status,  # 状态: 上面已经翻成英文码
        pageNum=pageNum,  # 页码: 原样透传
        pageSize=pageSize,  # 每页条数: 原样透传
    )
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def get_contract(contractId: int) -> str:  # 只收一个参数: 合同的数字ID
    """查一份合同的完整信息: 合同名称、供应商、金额、付款条款、生效/到期/签署日期、状态、审批意见、终止原因、合同文本地址

    什么时候用:
    - 用户问"这份合同付款怎么约定的""什么时候到期""为什么终止了"时用;
    - 用户要合同原件, 返回里的 contractFile 是 /profile/... 这样的相对路径,
      告诉用户到管理端"合同管理"里打开, 不要把相对路径当完整链接发出去;
    - 只有合同号没有ID时, 先用 query_contracts 按单号查出 contractId。

    合同不存在时会直接报错(后端的中文原因), 不要自己编一份。

    Args:
        contractId: 合同的数字ID(不是 CT 开头的单号); 只有单号时先用 query_contracts 查ID。
    """
    data = await call_java("GET", f"/srm/contract/selectContractById/{contractId}")  # ID 拼在路径里
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def query_receipts(
    receiptNo: str | None = None,  # 收货单号: 模糊匹配, 不传就查全部
    orderNo: str | None = None,  # 订单号: 按"这张订单收了几次货"查时传, 模糊匹配
    receiveDateFrom: str | None = None,  # 到货日期起: yyyy-MM-dd, 不传就不限开始日期
    receiveDateTo: str | None = None,  # 到货日期止: yyyy-MM-dd, 不传就不限结束日期
    pageNum: int = 1,  # 第几页: 从 1 开始
    pageSize: int = 20,  # 每页条数: 默认 20, 调太大会把模型的上下文撑爆
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """查收货单列表(收货单号、订单号、供应商、送货单号、到货日期、收货行数 itemCount、收货总数量 totalQuantity)

    什么时候用:
    - 用户问"收过哪些货""这张订单到货了没有""上周收了什么"这类列表问题时用;
    - 想知道某张订单分几次收的、一共收了多少, 按 orderNo 查它;
    - 收货单保存即生效, 没有草稿/审批这些状态, 所以这个工具没有 status 参数, 别去编一个状态出来。

    这里只有单头(行数和总数量是汇总值), 逐行收了多少明细不在这里,
    要按物料看数量, 让用户到管理端"收货管理"打开单据看;
    查不到就如实说没查到, 不要编造收货单号。

    Args:
        receiptNo: 收货单号, 支持模糊匹配, 如 "GR2026"。
        orderNo: 采购订单号, 支持模糊匹配; 用户问"某张订单收了几次"时先传它。
        receiveDateFrom: 到货日期起, 格式 yyyy-MM-dd, 如 "2026-11-01"。
        receiveDateTo: 到货日期止, 格式 yyyy-MM-dd, 如 "2026-11-30"。
        pageNum: 第几页, 默认 1。
        pageSize: 每页多少条, 默认 20, 要一次看全可调到 50。
    """
    data = await call_java(  # 调前端同一个列表接口, 值为 None 的参数 httpx 会自动丢掉
        "GET",  # 查询类接口用 GET
        "/srm/receipt/selectReceiptList",  # 收货单列表接口
        receiptNo=receiptNo,  # 收货单号: 原样透传
        orderNo=orderNo,  # 订单号: 原样透传
        receiveDateFrom=receiveDateFrom,  # 到货日期起: 原样透传
        receiveDateTo=receiveDateTo,  # 到货日期止: 原样透传
        pageNum=pageNum,  # 页码: 原样透传
        pageSize=pageSize,  # 每页条数: 原样透传
    )
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def list_receivable_orders() -> str:  # 不收参数: 后端这个接口本身就不用查询条件
    """查当前还能收货的订单清单(订单号、供应商、金额、状态、采购员), 不分页, 一次全给

    什么时候用:
    - 用户问"哪些订单还能收货""还能补收哪几单""建收货单要选哪些订单"时, 用它, 不要用 query_orders 手动筛;
    - 这里只返回"状态是待发货或部分到货, 且至少还有一行没把订购数量收满"的订单,
      已经全部收齐、已关闭、已取消的单都不会出现, 所以数量比订单总数少是正常的;
    - 想看某张订单每行还差多少, 拿到订单号后换 get_order 看明细的 quantity 与 receivedQuantity。

    没有可收订单时返回空列表, 如实说"当前没有可收货的订单", 不要编造订单号。
    """
    data = await call_java("GET", "/srm/receipt/selectReceivableOrderList")  # 可收货订单接口: 没参数, 不用拼查询串
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


# 履约交付专家挂哪几个工具: 图那边直接 import 这个列表挂上去, 不用再回头改本文件
FULFILLMENT_TOOLS = [
    query_orders,  # 查采购订单列表
    get_order,  # 查订单详情(含明细与累计收货量)
    query_contracts,  # 查合同列表
    get_contract,  # 查合同详情
    query_receipts,  # 查收货单列表
    list_receivable_orders,  # 查还能收货的订单(建收货单前用)
]
