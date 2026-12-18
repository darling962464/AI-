"""
动作执行器: 全流程里唯一真正去改业务数据的地方

为什么单独一个文件:
写工具(agent/tools/action.py)只做一件事——把"准备做什么"记成一张待确认卡片, 业务表一分不动。
用户在前端卡片上点了「确认执行」, 确认接口才把卡片的 action_code 和 params 拿到这里,
按 action_code(6 选 1)真正去调 SpringBoot 的写接口。这样 AI 永远不能自作主张落库,
每一步改数据都得先过人的眼睛。

为什么 token 是参数传进来的, 不像工具那样从 ContextVar 取:
确认接口是用户点按钮新发的一个独立请求, 它没有"对话请求"那套上下文抽屉;
所以确认接口用 AuthDep 校验后, 把原始 token 当参数交给这里, 一层层原样带到 SpringBoot。

为什么每调一次都要自己看 code:
SpringBoot 的业务失败(比如"仅草稿状态的询价单可发布")走的是 GlobalExceptionHandler,
返回 HTTP 200 + {code:500, msg:"..."} —— HTTP 层看是"成功", httpx 不会抛异常, core/java_client.py 也不管业务码。
所以这里每调一次都要检查 code, 失败就把 Java 的中文原因原样抛成 ApiError,
由确认接口写回 status=3, 用户才能在消息里看到"为什么没执行成功"。

为什么先查详情、再执行:
1. 结果要能说"已发布询价单 RFQ202612010001", 而不是"已发布 #12" —— 单号只有查详情才拿得到
   (6 个写接口里只有 convertInquiry / convertOrder 会回传新单号, 其余 4 个只回一句"操作成功");
2. 查询放在写之前: 万一查询就失败了, 业务数据还没动, 不会出现"改成功了却报失败"的糊涂账。

成功返回一句话, 失败抛 ApiError; 这里不碰数据库, 卡片的 status / result 由服务层用 mark_action 记录。
"""
from core.exceptions import ApiError  # 项目内: 业务异常(消息就是给用户看的中文)
from core.java_client import java_get_async, java_post_async, java_put_async  # 项目内: 调 SpringBoot 的异步客户端


async def execute_action(action_code: str, params: dict, token: str) -> str:
    """执行一张已确认的卡片, 返回一句中文结果(带单号); 失败抛 ApiError

    :param action_code: 动作编号, 6 选 1, 与写工具名、卡片里的 action 完全一致
    :param params: 卡片落库时带的执行参数(写工具生成, 确认时原样传进来)
    :param token: 确认请求的用户 token, 原样透传给 SpringBoot
    :return: 例如 "已发布询价单 RFQ202612010001, 现在进入报价中, 供应商可以开始报价"
    """
    if action_code == "submit_purchase_requirement":  # ① 提交采购申请(草稿 -> 待审批)
        requirement_id = params.get("requirementId")  # 卡片带来的申请数字ID
        detail = await java_get_async(f"/srm/purchaseRequirement/selectRequirementById/{requirement_id}", token=token)  # 先查详情: 拿申请单号
        if detail.get("code") != 200:  # 查不到就不用往下走了(这时业务数据还没动, 安全)
            raise ApiError(detail.get("msg") or "采购申请查询失败")
        requirement_no = (detail.get("data") or {}).get("requirementNo")  # 申请单号(形如 PR202612010001)
        data = await java_put_async(f"/srm/purchaseRequirement/submitRequirement/{requirement_id}", token=token)  # 真正提交: 后端把状态改成待审批
        if data.get("code") != 200:  # 业务失败(如状态已被人改过): 把中文原因抛出去
            raise ApiError(data.get("msg") or "提交采购申请失败")
        return f"已提交采购申请 {requirement_no}, 现在进入待审批; 后端返回: {data.get('msg')}"  # 一句人话结果, 交给助手消息

    elif action_code == "convert_requirement_to_inquiry":  # ② 申请转询价(整单生成询价草稿)
        requirement_id = params.get("requirementId")  # 来源采购申请的数字ID
        detail = await java_get_async(f"/srm/purchaseRequirement/selectRequirementById/{requirement_id}", token=token)  # 查来源申请详情: 拿来源单号
        if detail.get("code") != 200:  # 查询失败时还没动业务数据, 直接报错最安全
            raise ApiError(detail.get("msg") or "采购申请查询失败")
        requirement_no = (detail.get("data") or {}).get("requirementNo")  # 来源申请单号, 让用户确认没转错单
        body = {  # 请求体字段与后端 Inquiry 实体一一对应
            "requirementId": requirement_id,  # 来源申请ID
            "title": params.get("title"),  # 询价标题(用户给过才会落到卡片上)
            "deadline": params.get("deadline"),  # 报价截止时间, 字符串 yyyy-MM-dd HH:mm:ss, Jackson 能直接转成 Date
        }
        data = await java_post_async("/srm/inquiry/convertInquiry", body=body, token=token)  # 真正转询价: 生成草稿并回写申请状态
        if data.get("code") != 200:  # 业务失败(如申请状态不对/时间已过): 中文原因原样抛出
            raise ApiError(data.get("msg") or "采购申请转询价失败")
        inquiry_no = data.get("inquiryNo")  # 新询价单号: Controller 单独放在响应顶层, 不在 data 里
        return f"已由采购申请 {requirement_no} 生成询价单 {inquiry_no}(草稿), 还需要再发布才进入报价中"

    elif action_code == "publish_inquiry":  # ③ 发布询价(草稿 -> 报价中)
        inquiry_id = params.get("inquiryId")  # 询价的数字ID
        detail = await java_get_async(f"/srm/inquiry/selectInquiryById/{inquiry_id}", token=token)  # 查询价详情: 拿询价单号
        if detail.get("code") != 200:  # 查询失败时业务数据还没动
            raise ApiError(detail.get("msg") or "询价单查询失败")
        inquiry_no = (detail.get("data") or {}).get("inquiryNo")  # 询价单号(形如 RFQ202612010001)
        data = await java_put_async(f"/srm/inquiry/publishInquiry/{inquiry_id}", token=token)  # 真正发布: 后端还会校验明细与受邀供应商
        if data.get("code") != 200:  # 业务失败: 把后端的中文原因带给用户
            raise ApiError(data.get("msg") or "发布询价单失败")
        return f"已发布询价单 {inquiry_no}, 现在进入报价中, 供应商可以开始报价"

    elif action_code == "award_inquiry":  # ④ 询价定标(已截止 -> 已定标)
        inquiry_id = params.get("inquiryId")  # 询价的数字ID
        supplier_id = params.get("supplierId")  # 中标供应商的数字ID(卡片参数叫 supplierId)
        reason = params.get("reason")  # 定标理由(卡片参数叫 reason)
        detail = await java_get_async(f"/srm/inquiry/selectInquiryById/{inquiry_id}", token=token)  # 先查询价详情: 拿询价单号
        if detail.get("code") != 200:  # 查询失败时业务数据还没动
            raise ApiError(detail.get("msg") or "询价单查询失败")
        inquiry_no = (detail.get("data") or {}).get("inquiryNo")  # 询价单号
        quotation_data = await java_get_async(f"/srm/quotation/selectQuotationList/{inquiry_id}", token=token)  # 查这张询价的报价: 拿中标供应商名称和金额
        if quotation_data.get("code") != 200:  # 报价都查不到就不定标, 免得结果说不清定了多少钱
            raise ApiError(quotation_data.get("msg") or "报价查询失败")
        quotations = quotation_data.get("data") or []  # 报价列表; 后端没给 data 时兜成空列表
        quotation = next((item for item in quotations if item.get("supplierId") == supplier_id), None)  # 找到这家的报价快照
        supplier_name = (quotation or {}).get("supplierName") or f"供应商{supplier_id}"  # 供应商名称, 快照缺失时用ID兜底
        amount = float((quotation or {}).get("totalAmount") or 0)  # 中标金额(含税), 为空按 0 算
        body = {  # 请求体字段与后端 Inquiry 实体一一对应(注意两个字段名和卡片参数不一样)
            "inquiryId": inquiry_id,  # 询价单ID
            "awardSupplierId": supplier_id,  # 中标供应商ID: 后端字段叫 awardSupplierId
            "awardReason": reason,  # 定标理由: 后端字段叫 awardReason
        }
        data = await java_put_async("/srm/inquiry/awardInquiry", body=body, token=token)  # 真正定标: 后端还会校验供应商确实报了全部明细
        if data.get("code") != 200:  # 业务失败: 把后端的中文原因带给用户
            raise ApiError(data.get("msg") or "询价定标失败")
        return f"已把询价单 {inquiry_no} 定标给 {supplier_name}, 中标金额 {amount:,.2f} 元, 定标理由: {reason}; 现在可以转订单"

    elif action_code == "convert_inquiry_to_order":  # ⑤ 询价转订单(已定标 -> 订单草稿)
        inquiry_id = params.get("inquiryId")  # 来源询价的数字ID
        detail = await java_get_async(f"/srm/inquiry/selectInquiryById/{inquiry_id}", token=token)  # 查询价详情: 拿来源单号
        if detail.get("code") != 200:  # 查询失败时业务数据还没动
            raise ApiError(detail.get("msg") or "询价单查询失败")
        inquiry_no = (detail.get("data") or {}).get("inquiryNo")  # 来源询价单号
        data = await java_post_async("/srm/order/convertOrder", body={"sourceInquiryId": inquiry_id}, token=token)  # 真正转订单: 后端字段叫 sourceInquiryId
        if data.get("code") != 200:  # 业务失败(如已生成过订单/供应商不是合格状态)
            raise ApiError(data.get("msg") or "询价转订单失败")
        order_no = (data.get("data") or {}).get("orderNo")  # 新订单号: convertOrder 返回 success(订单对象), 单号在 data.orderNo
        return f"已由询价单 {inquiry_no} 生成订单草稿 {order_no}, 还需要提交审批"

    elif action_code == "submit_purchase_order":  # ⑥ 提交采购订单(草稿 -> 待审批)
        order_id = params.get("purchaseOrderId")  # 订单的数字ID
        detail = await java_get_async(f"/srm/order/selectOrderById/{order_id}", token=token)  # 先查订单详情: 拿订单号
        if detail.get("code") != 200:  # 查询失败时业务数据还没动
            raise ApiError(detail.get("msg") or "采购订单查询失败")
        order_no = (detail.get("data") or {}).get("orderNo")  # 订单号(形如 PO202612010001)
        data = await java_put_async(f"/srm/order/submitOrder/{order_id}", token=token)  # 真正提交: 后端还会复核供应商是否合格
        if data.get("code") != 200:  # 业务失败: 把后端的中文原因带给用户
            raise ApiError(data.get("msg") or "提交采购订单失败")
        return f"已提交采购订单 {order_no}, 现在进入待审批"

    raise ApiError(f"不支持的动作编号: {action_code}, 请刷新页面后重新发起")  # 兜底: 库里的 action_code 被改坏了(6 个之外一律拒绝)
