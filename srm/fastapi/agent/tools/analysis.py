"""
数据分析专家(analysis)的统计工具: 询价状态分布、供应商中标排名、供应商订单金额汇总、待审批数量

这个文件只干一件事: 把 SpringBoot 现有的列表接口拉回来, 在 Python 里数条数、加金额、排个名。
为什么不自己写 SQL 统计:
工具带的是当前登录用户的 token, 走的就是前端页面在调的同一批查询接口,
谁能看到哪些单子由 SpringBoot 的数据权限统一管, 自己连库统计反而可能看到别人的数据。

统计口径(重要, 回答时必须说明):
列表接口一次最多拉 500 条, 所以在本地数出来的是"最近 500 条"的结果, 不是全库;
接口返回的 total 才是真实总条数, 两者不一致就如实告诉用户"只统计了前 500 条"。

两个跟后端字段名有关的注意点:
1. 询价列表接口不返回中标供应商和中标金额(只有详情接口才有), 所以
   rank_suppliers_by_award 要先用列表拿到 inquiryId, 再并发查详情, 见该工具里的说明;
2. "待审批"三张单的英文码不一样: 申请是 PENDING, 订单是 PENDING_AUDIT, 合同是 PENDING,
   别拿同一个码套三张表。

返回什么:
工具统一返回 JSON 字符串(见 base.py), 汇总结果默认只给前 10 名, 条数用 topN 控制,
不要指望 to_text 截断——它只认 {total, rows} 这种分页列表, 本地汇总出来的字典它管不住,
所以这里自己把条数和单号列表都压小。
"""
import asyncio  # 标准库: 并发去查多张询价详情, 不用一张一张排队等

from langchain.tools import tool  # 第三方: 把普通函数包成模型能看懂的"工具"(带名字、说明、参数表)

from agent.tools.base import call_java, to_text  # 项目内: 代当前用户调 SpringBoot + 结果转字符串并截断

# 询价状态英文码 -> 中文: 统计结果要给模型和用户看, 直接把码翻成人话(见 Inquiry.status 注释)
INQUIRY_STATUS_LABELS = {
    "DRAFT": "草稿",  # 草稿: 还没发布
    "QUOTING": "报价中",  # 报价中: 已发布, 等供应商报价
    "CLOSED_QUOTE": "已截止",  # 已截止: 不能再报价, 可以定标
    "AWARDED": "已定标",  # 已定标: 已经选出中标供应商
    "FAILED": "已流标",  # 已流标: 报价不足等原因作废
    "CANCELLED": "已关闭",  # 已关闭: 采购员人为关掉的
}


@tool(parse_docstring=True)  # 注册成模型能调用的工具: 名字取函数名, 说明取下面的 docstring
async def count_inquiries_by_status(
    createTimeFrom: str | None = None,  # 创建时间起: yyyy-MM-dd, 不传就不限开始时间
    createTimeTo: str | None = None,  # 创建时间止: yyyy-MM-dd, 不传就不限结束时间
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """按状态统计询价单数量(草稿/报价中/已截止/已定标/已流标/已关闭各几张)

    什么时候用:
    - 用户问"现在各状态的询价单有多少""哪些询价还没定标"这种要数量、要分布的问题时用;
    - 只数条数, 不返回单号明细; 想看具体是哪些单, 换 query_inquiries;
    - 只数询价单; 申请、订单、合同的待办数量换 count_pending_approvals。

    统计口径: 最多统计最近 500 条(接口一次能拉的上限), 接口真实总条数会一起返回,
    两者不一致时, 回答里必须说清"只统计了前 500 条", 不要当成全量。

    Args:
        createTimeFrom: 创建时间起, 格式 yyyy-MM-dd, 如 "2026-01-01", 不传就不限开始时间。
        createTimeTo: 创建时间止, 格式 yyyy-MM-dd, 如 "2026-12-31", 不传就不限结束时间。
    """
    data = await call_java(  # 调前端同一个询价列表接口, 一次拉 500 条回来本地数
        "GET",  # 查询类接口用 GET
        "/srm/inquiry/selectInquiryList",  # 询价单列表接口
        createTimeFrom=createTimeFrom,  # 创建时间起: 原样透传
        createTimeTo=createTimeTo,  # 创建时间止: 原样透传
        pageNum=1,  # 固定第 1 页
        pageSize=500,  # 一次拉到上限 500, 统计够用
    )
    rows = data.get("rows") or []  # 列表行; 一条都没查到时是 null, 用 or [] 兜住
    counts: dict[str, int] = {}  # 状态码 -> 条数
    for row in rows:  # 逐条看状态, 数一数
        status = row.get("status") or "UNKNOWN"  # 状态码; 理论上有值, 兜一下空值
        counts[status] = counts.get(status, 0) + 1  # 这个状态 +1
    items = [  # 整理成模型好读的列表: 状态码、中文名、条数
        {"status": status, "statusName": INQUIRY_STATUS_LABELS.get(status, status), "count": count}
        for status, count in sorted(counts.items(), key=lambda kv: kv[1], reverse=True)  # 条数多的排前面
    ]
    total = int(data.get("total") or 0)  # 接口说的真实总条数(不受 500 条上限影响)
    result = {  # 汇总结果: 先说统计口径, 再给明细
        "basedOn": f"按创建时间筛选后统计最近 {len(rows)} 条询价单(接口共 {total} 条)",
        "total": len(rows),  # 实际统计到的条数
        "items": items,  # 各状态的数量
    }
    if total > len(rows):  # 接口说还有更多, 但只拉了 500 条
        result["note"] = "只统计了前 500 条, 不是全量"  # 提醒模型回答时带上这句
    return to_text(result)  # 转 JSON 字符串交给模型


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def rank_suppliers_by_award(
    topN: int = 10,  # 返回前几名: 默认 10, 后面会夹到 1~50
    createTimeFrom: str | None = None,  # 询价创建时间起: yyyy-MM-dd, 不传就不限开始时间
    createTimeTo: str | None = None,  # 询价创建时间止: yyyy-MM-dd, 不传就不限结束时间
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """供应商中标排名: 已定标询价按中标金额从高到低排, 给出中标次数和中标单号

    什么时候用:
    - 用户问"哪家供应商中标最多/金额最高""各供应商中标情况排名"时用;
    - 只算已定标(AWARDED)的询价, 草稿、报价中、流标的不参与;
    - 想看单笔报价的对比、推荐中标供应商, 换 get_quotation_comparison;
    - 想按订单金额看供应商贡献, 换 summarize_order_amount(那个算的是订单, 不是中标)。

    统计口径:
    - 先查最近 500 条已定标询价, 再逐张查详情拿中标供应商和中标金额(列表接口不带这两个字段);
    - 每次最多细查 50 张询价单, 超过就只统计最近 50 张, 回答里必须说明;
    - 金额单位: 元, 保留两位小数。

    Args:
        topN: 返回前几名, 默认 10, 最多 50。
        createTimeFrom: 询价创建时间起, 格式 yyyy-MM-dd, 如 "2026-01-01", 不传就不限开始时间。
        createTimeTo: 询价创建时间止, 格式 yyyy-MM-dd, 如 "2026-12-31", 不传就不限结束时间。
    """
    data = await call_java(  # 先拉已定标的询价列表, 只拿 ID 和单号
        "GET",  # 查询类接口用 GET
        "/srm/inquiry/selectInquiryList",  # 询价单列表接口
        status="AWARDED",  # 固定只要已定标的: 其他状态没有中标供应商
        createTimeFrom=createTimeFrom,  # 询价创建时间起: 原样透传
        createTimeTo=createTimeTo,  # 询价创建时间止: 原样透传
        pageNum=1,  # 固定第 1 页
        pageSize=500,  # 一次拉到上限 500
    )
    rows = data.get("rows") or []  # 已定标询价列表
    total = int(data.get("total") or 0)  # 接口说的已定标总条数
    picked = rows[:50]  # 详情只能一张张查, 最多查 50 张, 别把 SpringBoot 打爆
    details = await asyncio.gather(  # 50 张详情一起发出去等, 比一张一张排队快得多
        *(call_java("GET", f"/srm/inquiry/selectInquiryById/{row.get('inquiryId')}") for row in picked),  # 每张询价查一次详情
        return_exceptions=True,  # 中间某张查失败不拖垮其他张, 事后数一下跳过了几张
    )
    group: dict[str, dict] = {}  # 供应商名称 -> 中标汇总
    skipped = 0  # 详情没查成的张数
    for detail in details:  # 逐张详情汇总
        if isinstance(detail, BaseException):  # 这张没查成(可能刚被删、可能接口报错)
            skipped += 1  # 记一笔, 最后告诉模型有几张没算
            continue  # 跳过, 不中断统计
        inquiry = detail.get("data") or {}  # 详情本体: 中标供应商、中标金额都在这里
        supplier_name = inquiry.get("awardSupplierName") or "未知供应商"  # 中标供应商名称快照
        amount = float(inquiry.get("awardTotalAmount") or 0)  # 中标金额; 为空按 0 算
        bucket = group.setdefault(  # 这家供应商第一次出现就建个汇总格子
            supplier_name,
            {"supplierName": supplier_name, "winCount": 0, "totalAmount": 0.0, "inquiryNos": []},
        )
        bucket["winCount"] += 1  # 中标次数 +1
        bucket["totalAmount"] += amount  # 中标金额累加
        if len(bucket["inquiryNos"]) < 5:  # 单号只留前 5 个, 留太多结果会很长
            bucket["inquiryNos"].append(inquiry.get("inquiryNo"))  # 记下这张单的询价单号
    items = sorted(group.values(), key=lambda item: item["totalAmount"], reverse=True)[: min(max(topN, 1), 50)]  # 按金额倒序, topN 夹到 1~50
    for item in items:  # 把浮点累加的尾巴抹掉, 只留两位小数
        item["totalAmount"] = round(item["totalAmount"], 2)  # 如 1234.5600000001 -> 1234.56
    result = {  # 汇总结果: 先说统计口径, 再给排名
        "basedOn": f"已定标询价共 {total} 条, 本次统计最近 {len(picked)} 条",
        "items": items,  # 供应商排名
    }
    if not picked:  # 一条已定标询价都没有, 没法排名
        result["note"] = "没有查到已定标的询价单, 无法排名"  # 让模型如实回答, 别编数据
    elif total > len(picked) or skipped:  # 有截断或者有查不成的
        notes = []  # 把要说清的提醒收在一起
        if total > len(picked):  # 只统计了最近 50 张
            notes.append(f"已定标共 {total} 条, 只细查了最近 {len(picked)} 条")
        if skipped:  # 有几张详情没查到
            notes.append(f"有 {skipped} 张询价详情没查到, 未计入")
        result["note"] = "; ".join(notes)  # 合成一句, 回答时带上
    return to_text(result)  # 转 JSON 字符串交给模型


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def summarize_order_amount(
    createTimeFrom: str | None = None,  # 订单创建时间起: yyyy-MM-dd, 不传就不限开始时间
    createTimeTo: str | None = None,  # 订单创建时间止: yyyy-MM-dd, 不传就不限结束时间
    supplierId: int | None = None,  # 供应商ID: 只看某一家时传, 不传就不限供应商
    topN: int = 10,  # 返回前几名: 默认 10, 后面会夹到 1~50
) -> str:  # 工具返回 JSON 字符串, 模型只吃字符串
    """按供应商汇总采购订单金额: 每家供应商几单、合计多少钱, 从高到低排

    什么时候用:
    - 用户问"各供应商今年下了多少订单/花了多少钱""采购金额前三的供应商"时用;
    - 金额算的是订单含税总金额 amount, 不是已收货金额, 也不是合同金额;
    - 想看单张订单明细, 换 query_orders / get_order;
    - 想看中标金额排名, 换 rank_suppliers_by_award。

    统计口径: 最多统计最近 500 条订单, 接口真实总条数会一起返回,
    两者不一致时, 回答里必须说清"只统计了前 500 条";
    金额单位: 元, 保留两位小数。

    Args:
        createTimeFrom: 订单创建时间起, 格式 yyyy-MM-dd, 如 "2026-01-01", 不传就不限开始时间。
        createTimeTo: 订单创建时间止, 格式 yyyy-MM-dd, 如 "2026-12-31", 不传就不限结束时间。
        supplierId: 供应商的数字ID; 只有名称时先用 query_suppliers 查ID, 不要自己编。
        topN: 返回前几名, 默认 10, 最多 50。
    """
    data = await call_java(  # 调前端同一个订单列表接口, 一次拉 500 条回来本地加
        "GET",  # 查询类接口用 GET
        "/srm/order/selectOrderList",  # 采购订单列表接口
        createTimeFrom=createTimeFrom,  # 订单创建时间起: 原样透传
        createTimeTo=createTimeTo,  # 订单创建时间止: 原样透传
        supplierId=supplierId,  # 供应商ID: 原样透传, 不传就不限供应商
        pageNum=1,  # 固定第 1 页
        pageSize=500,  # 一次拉到上限 500
    )
    rows = data.get("rows") or []  # 订单列表; 一条都没查到时是 null, 用 or [] 兜住
    total = int(data.get("total") or 0)  # 接口说的真实总条数
    group: dict[str, dict] = {}  # 供应商名称 -> 金额汇总
    for row in rows:  # 逐张订单往供应商的格子里加
        supplier_name = row.get("supplierName") or "未知供应商"  # 供应商名称快照, 没有就给个兜底名
        amount = float(row.get("amount") or 0)  # 这张订单的含税总金额; 为空按 0 算
        bucket = group.setdefault(  # 这家供应商第一次出现就建个汇总格子
            supplier_name,
            {"supplierName": supplier_name, "orderCount": 0, "totalAmount": 0.0},
        )
        bucket["orderCount"] += 1  # 订单数 +1
        bucket["totalAmount"] += amount  # 金额累加
    items = sorted(group.values(), key=lambda item: item["totalAmount"], reverse=True)[: min(max(topN, 1), 50)]  # 按金额倒序, topN 夹到 1~50
    for item in items:  # 把浮点累加的尾巴抹掉, 只留两位小数
        item["totalAmount"] = round(item["totalAmount"], 2)  # 如 1234.5600000001 -> 1234.56
    result = {  # 汇总结果: 先说统计口径, 再给每家汇总和总计
        "basedOn": f"按筛选条件统计最近 {len(rows)} 条订单(接口共 {total} 条)",
        "orderCount": len(rows),  # 实际统计到的订单数
        "totalAmount": round(sum(float(row.get("amount") or 0) for row in rows), 2),  # 这批订单的总金额
        "items": items,  # 供应商金额排名
    }
    if not rows:  # 一张订单都没查到
        result["note"] = "没有查到符合条件的订单"  # 让模型如实说没查到, 别编单号
    elif total > len(rows):  # 接口说还有更多, 但只拉了 500 条
        result["note"] = "只统计了前 500 条订单, 不是全量"  # 提醒模型回答时带上这句
    return to_text(result)  # 转 JSON 字符串交给模型


@tool(parse_docstring=True)  # 注册成模型能调用的工具
async def count_pending_approvals() -> str:  # 不收参数: 待审批数量就是当前这三类的总数
    """统计当前待审批的单据数量: 采购申请、采购订单、采购合同各有多少张等着审

    什么时候用:
    - 用户问"现在有多少待审批""审批积压得怎么样"这种要数量的总体问题时用;
    - 只给数量, 不给单号明细; 想看具体是哪些单, 换 query_purchase_requirements(状态传 待审批)、
      query_orders(状态传 待审批)、query_contracts(状态传 审批中);
    - 这里的数量是列表接口的 total, 不受 500 条上限影响, 是准确的当前总数。

    注意: 只数"待审批"这一种状态, 草稿、已驳回、已通过的不算;
    用户如果问"我提交的单审批到哪了", 那是查进度, 按单号查详情更准, 不要用这个工具。

    """
    requirement = await call_java(  # 采购申请列表: 待审批状态叫 PENDING
        "GET",  # 查询类接口用 GET
        "/srm/purchaseRequirement/selectRequirementList",  # 采购申请列表接口
        status="PENDING",  # 申请单的"待审批"码
        pageNum=1,  # 第 1 页
        pageSize=1,  # 只要 total, 拉一条意思一下, 不用把数据拉回来
    )
    order = await call_java(  # 采购订单列表: 待审批状态叫 PENDING_AUDIT, 别跟申请混
        "GET",  # 查询类接口用 GET
        "/srm/order/selectOrderList",  # 采购订单列表接口
        status="PENDING_AUDIT",  # 订单的"待审批"码
        pageNum=1,  # 第 1 页
        pageSize=1,  # 只要 total
    )
    contract = await call_java(  # 采购合同列表: 审批中状态叫 PENDING, 跟申请同码不同表
        "GET",  # 查询类接口用 GET
        "/srm/contract/selectContractList",  # 采购合同列表接口
        status="PENDING",  # 合同的"审批中"码
        pageNum=1,  # 第 1 页
        pageSize=1,  # 只要 total
    )
    result = {  # 三类各给一个数, 再补一句口径说明
        "pendingRequirements": int(requirement.get("total") or 0),  # 待审批的采购申请数
        "pendingOrders": int(order.get("total") or 0),  # 待审批的采购订单数
        "pendingContracts": int(contract.get("total") or 0),  # 审批中的采购合同数
        "note": "按列表接口 total 统计, 只算待审批状态, 不含草稿和已驳回",  # 回答时可以带上
    }
    return to_text(result)  # 转 JSON 字符串交给模型


# 数据分析专家挂哪几个工具: 图那边直接 import 这个列表挂上去, 不用再回头改本文件
ANALYSIS_TOOLS = [
    count_inquiries_by_status,  # 询价按状态计数
    rank_suppliers_by_award,  # 已定标询价按中标金额排供应商
    summarize_order_amount,  # 订单按供应商汇总金额
    count_pending_approvals,  # 申请/订单/合同待审批数量
]
