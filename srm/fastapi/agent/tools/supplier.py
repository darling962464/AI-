"""
供应商物料专家(supplier)的只读工具: 查供应商档案、供应商资质附件、物料档案、采购价目

这个文件只干一件事: 把 SpringBoot 现有的 /srm/** 查询接口, 包装成模型能自己调用的工具。
5 个工具全是"只看不改": 查列表、查详情、看附件, 一条业务数据都不会动。
真正会改数据的动作在 tools/action.py 里, 而且那边也只是先落一条待确认记录, 等用户点确认才执行。

为什么工具里不写 SQL:
工具带的是当前登录用户的 token, 调的就是前端页面在调的同一批接口,
谁能看到哪些供应商、物料、价目由 SpringBoot 的数据权限统一管, 和手工操作完全一致, 不会绕过权限。

两个跟后端字段名有关的注意点:
1. 供应商状态、分级在后端存的是英文码(QUALIFIED / STRATEGIC), 用户和模型常说中文,
   进工具时先用下面的字典翻一道, 翻不到就原样传下去, 让后端报中文错, 比瞎猜一个码安全。
2. 价目的"有效期状态"后端筛选参数叫 statusType(不是返回字段 expireStatus), 工具对外
   仍叫 expireStatus 方便模型理解, 真正传参时换成 statusType, 见 query_price_list。

返回什么:
列表接口是 {total, rows}, 详情/附件接口是 {code, msg, data}; 工具统一返回 JSON 字符串(见 base.py),
超过 4000 字会被 to_text 自动截断并注明"已截断", 免得撑爆模型的上下文。
"""
from langchain.tools import tool  # 第三方: 把普通函数包成模型能看懂的"工具"(带名字、说明、参数表)

from agent.tools.base import call_java, to_text  # 项目内: 代当前用户调 SpringBoot + 结果转字符串并截断

# 供应商状态: 后端存英文码, 用户常说中文, 进工具时统一翻成英文码(见 Supplier.supplierStatus 注释)
SUPPLIER_STATUS = {
    "合格": "QUALIFIED",  # 合格: 正常合作中, 只有这种能下单、签约
    "暂停": "SUSPENDED",  # 暂停: 暂时停止合作, 恢复后再改回合格
    "淘汰": "ELIMINATED",  # 淘汰: 合作结束, 一般不再启用
    "黑名单": "BLACKLIST",  # 黑名单: 有严重问题, 不再合作
}

# 供应商分级: 同上, 中英两种写法都收; 翻不到就原样传下去, 让后端自己报错
SUPPLIER_LEVEL = {
    "战略": "STRATEGIC",  # 战略: 长期深度合作, 优先级最高
    "核心": "CORE",  # 核心: 主力供应商
    "普通": "GENERAL",  # 普通: 常规合作
    "备选": "BACKUP",  # 备选: 临时补位用
}

# 价目有效期状态的口语对照: 后端只认 未生效/生效中/即将到期/已到期 这四个中文值,
# 用户常说"有效""过期", 这里顺手对一下; 对不上就原样传, 后端按"没有这个状态"处理
PRICE_EXPIRE_STATUS = {
    "有效": "生效中",  # 口语"有效" -> 后端叫"生效中"
    "正常": "生效中",  # 口语"正常" -> 生效中
    "快到期": "即将到期",  # 口语"快到期" -> 即将到期(30 天内失效)
    "即将过期": "即将到期",  # 口语"即将过期" -> 即将到期
    "过期": "已到期",  # 口语"过期" -> 已到期
    "失效": "已到期",  # 口语"失效" -> 已到期
    "未开始": "未生效",  # 口语"未开始" -> 未生效(生效日期还没到)
}


@tool(parse_docstring=True)  # 注册成模型能调用的工具: 名字取函数名, 说明取下面的 docstring
async def query_suppliers(
    supplierCode: str | None = None,  # 供应商编码: 模糊匹配, 不传就查全部
    supplierName: str | None = None,  # 供应商名称: 模糊匹配, 按公司名找时用
    supplierStatus: str | None = None,  # 状态: 中文英文都行, 进来先翻成后端认的英文码
    supplierLevel: str | None = None,  # 分级: 中文英文都行, 进来先翻成后端认的英文码
    pageNum: int = 1,  # 第几页: 从 1 开始
    pageSize: int = 20,  # 每页条数: 默认 20, 调太大会把模型的上下文撑爆
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """查供应商档案列表(编码、名称、分级、状态、联系人、电话、负责采购员)

    什么时候用:
    - 用户问"有哪些合格供应商""战略供应商有哪几家""S2026 开头的供应商"这类列表问题时用;
    - 用户只给了供应商名称或编码, 而后续查附件、查价目、定标要 supplierId 时, 先用它查出数字ID;
    - 要看开户行、银行账号、备注等档案细节, 换 get_supplier(列表字段够看时不用再查详情);
    - 要看这家供应商上传的资质文件, 换 get_supplier_files;
    - 要看这家供应商报给我们的采购价, 换 query_price_list。

    查不到就如实说没查到, 不要编造供应商编码或名称。
    默认只给前 20 条, 用户嫌少就把 pageSize 调大。

    Args:
        supplierCode: 供应商编码, 支持模糊匹配, 如 "S2026"。
        supplierName: 供应商名称, 支持模糊匹配, 如 "办公"。
        supplierStatus: 状态, 可传英文码 QUALIFIED/SUSPENDED/ELIMINATED/BLACKLIST, 也可传中文 合格/暂停/淘汰/黑名单。
        supplierLevel: 分级, 可传英文码 STRATEGIC/CORE/GENERAL/BACKUP, 也可传中文 战略/核心/普通/备选。
        pageNum: 第几页, 默认 1。
        pageSize: 每页多少条, 默认 20, 要一次看全可调到 50。
    """
    if supplierStatus:  # 用户/模型可能说"合格", 后端只认 QUALIFIED, 这里先翻一道
        supplierStatus = SUPPLIER_STATUS.get(supplierStatus, supplierStatus)  # 翻不到就原样透传, 让后端返回中文错误
    if supplierLevel:  # 分级同理: "战略" -> STRATEGIC
        supplierLevel = SUPPLIER_LEVEL.get(supplierLevel, supplierLevel)  # 翻不到就原样透传
    data = await call_java(  # 调前端同一个列表接口, 值为 None 的参数 httpx 会自动丢掉
        "GET",  # 查询类接口用 GET
        "/srm/supplier/selectSupplierList",  # 供应商档案列表接口
        supplierCode=supplierCode,  # 供应商编码: 原样透传
        supplierName=supplierName,  # 供应商名称: 原样透传
        supplierStatus=supplierStatus,  # 状态: 上面已经翻成英文码
        supplierLevel=supplierLevel,  # 分级: 上面已经翻成英文码
        pageNum=pageNum,  # 页码: 原样透传
        pageSize=pageSize,  # 每页条数: 原样透传
    )
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def get_supplier(supplierId: int) -> str:  # 只收一个参数: 供应商的数字ID
    """查一家供应商的完整档案: 全称、分级、状态、详细地址、开户行、银行账号、账户名称、负责采购员、标签、备注

    什么时候用:
    - 用户想知道某家供应商是哪个等级、现在能不能合作(状态是否合格);
    - 付款、签合同前要核对开户行和银行账号;
    - 用户只给了名称或编码, 不知道 supplierId 时, 先用 query_suppliers 按名称/编码查出 ID。

    注意: 这个接口不含资质附件, 附件换 get_supplier_files;
    供应商不存在或 ID 传错时会直接报错(后端的中文原因), 不要自己编一家出来。

    Args:
        supplierId: 供应商的数字ID(不是 S 开头的编码); 只有名称/编码时先用 query_suppliers 查ID。
    """
    data = await call_java("GET", f"/srm/supplier/selectSupplierById/{supplierId}")  # ID 拼在路径里
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def get_supplier_files(supplierId: int) -> str:  # 只收一个参数: 供应商的数字ID
    """查一家供应商上传的资质附件清单: 文件名、文件类型(扩展名)、文件大小、上传时间、访问地址

    什么时候用:
    - 用户问"这家供应商交了哪些资质文件""营业执照传了吗""资质齐不齐"时用;
    - 审核、定标前想确认这家有没有上传证明材料的, 先用它看清单。

    返回的是文件条目, 不是文件内容: 地址形如 /profile/upload/xxx.pdf,
    用户要下载就让他到管理端"供应商档案 - 附件"里点开, 不要把相对地址当成完整链接发出去。
    这家供应商没上传过文件时返回空列表, 如实说"没有上传附件", 不要编文件名。

    Args:
        supplierId: 供应商的数字ID(不是 S 开头的编码); 只有名称/编码时先用 query_suppliers 查ID。
    """
    data = await call_java("GET", f"/srm/supplierFile/selectFileList/{supplierId}")  # ID 拼在路径里
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def query_materials(
    materialCode: str | None = None,  # 物料编码: 模糊匹配, 不传就查全部
    materialName: str | None = None,  # 物料名称: 模糊匹配, 按名字找料时用
    categoryId: int | None = None,  # 分类ID: 只收数字ID, 传了会连"下级分类"一起查
    pageNum: int = 1,  # 第几页: 从 1 开始
    pageSize: int = 20,  # 每页条数: 默认 20, 调太大会把模型的上下文撑爆
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """查物料档案列表(编码、名称、规格型号、单位、所属分类全路径、是否关键件、默认税率、检验要求)

    什么时候用:
    - 用户问"有哪些物料""这类螺丝的物料编码是多少""哪个物料要检验"时用;
    - 用户只给了物料名称, 而查价目、看报价要 materialId 时, 先用它把名称换成数字ID;
    - 想按物料看供应商报的价, 换 query_price_list, 这个只给档案不给价格。

    categoryId 只能传数字ID: 传了会把该分类下面的子分类一起算进去;
    用户只说了分类名称、没有ID时, 改用 materialName 模糊查(如"螺丝"), 不要自己编一个分类ID。
    查不到就如实说没查到, 不要编造物料编码。

    Args:
        materialCode: 物料编码, 支持模糊匹配, 如 "MAT"。
        materialName: 物料名称, 支持模糊匹配, 如 "螺丝"。
        categoryId: 物料分类的数字ID(不是分类名称); 不确定ID就别传, 改用 materialName 查。
        pageNum: 第几页, 默认 1。
        pageSize: 每页多少条, 默认 20, 要一次看全可调到 50。
    """
    data = await call_java(  # 调前端同一个列表接口, 值为 None 的参数 httpx 会自动丢掉
        "GET",  # 查询类接口用 GET
        "/srm/material/selectMaterialList",  # 物料档案列表接口
        materialCode=materialCode,  # 物料编码: 原样透传
        materialName=materialName,  # 物料名称: 原样透传
        categoryId=categoryId,  # 分类ID: 原样透传, 不传就不限分类
        pageNum=pageNum,  # 页码: 原样透传
        pageSize=pageSize,  # 每页条数: 原样透传
    )
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def query_price_list(
    supplierId: int | None = None,  # 供应商ID: 只看某一家时传, 不传就查所有供应商的价
    materialId: int | None = None,  # 物料ID: 只看某个物料时传
    expireStatus: str | None = None,  # 有效期状态: 未生效/生效中/即将到期/已到期, 传了只看这一种
    pageNum: int = 1,  # 第几页: 从 1 开始
    pageSize: int = 20,  # 每页条数: 默认 20, 调太大会把模型的上下文撑爆
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """查采购价目列表: 某家供应商对某个物料的含税单价、税率、生效日期、失效日期、有效期状态

    什么时候用:
    - 用户问"这家供应商给我们的报价是多少""这个物料有没有签过价目""哪些价目快到期了"时用;
    - 比价、下单前核对"有没有现成的协议价", 也用这个;
    - 注意这里的价是**供应商报给我们的采购价**, 不是询价单里各家的临时报价;
      看某张询价单的报价/比价, 换 sourcing 那边的 query_quotations / get_quotation_comparison。

    返回里的 expireStatus 是后端算好的有效期状态(未生效/生效中/即将到期/已到期);
    筛选时 expireStatus 只认这四个中文值, 传"有效""过期"这类口语会自动对上。
    查不到就如实说没查到, 不要编一个价格出来。

    Args:
        supplierId: 供应商的数字ID; 不知道ID时先用 query_suppliers 按名称/编码查。
        materialId: 物料的数字ID; 不知道ID时先用 query_materials 按名称/编码查。
        expireStatus: 有效期状态, 只能传 未生效/生效中/即将到期/已到期(口语的"有效/过期"也能识别)。
        pageNum: 第几页, 默认 1。
        pageSize: 每页多少条, 默认 20, 要一次看全可调到 50。
    """
    if expireStatus:  # 用户可能说"有效""过期", 后端只认四个中文值, 先对口一下
        expireStatus = PRICE_EXPIRE_STATUS.get(expireStatus, expireStatus)  # 对不上就原样传, 后端按没这个状态处理
    data = await call_java(  # 调前端同一个列表接口, 值为 None 的参数 httpx 会自动丢掉
        "GET",  # 查询类接口用 GET
        "/srm/priceList/selectPriceListList",  # 采购价目列表接口
        supplierId=supplierId,  # 供应商ID: 原样透传
        materialId=materialId,  # 物料ID: 原样透传
        statusType=expireStatus,  # 关键: 后端筛选参数叫 statusType, 不是 expireStatus(那个是返回字段)
        pageNum=pageNum,  # 页码: 原样透传
        pageSize=pageSize,  # 每页条数: 原样透传
    )
    return to_text(data)  # 转 JSON 字符串交给模型, 太长自动截断


# 供应商物料专家挂哪几个工具: 图那边直接 import 这个列表挂上去, 不用再回头改本文件
SUPPLIER_TOOLS = [
    query_suppliers,  # 查供应商列表
    get_supplier,  # 查供应商档案详情
    get_supplier_files,  # 查供应商资质附件清单
    query_materials,  # 查物料档案
    query_price_list,  # 查采购价目(含有效期状态)
]
