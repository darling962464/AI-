"""
工具底座: 所有 AI 工具都从这里发请求、从这里把结果交给模型

为什么单独一个文件:
工具就像模型的"手", 每个工具都要干同样三件事, 写十几份很容易漏:
1. 带上当前用户的 token 去调 SpringBoot(工具的入参里没有 token, 模型完全看不到凭证)
2. 业务失败(code != 200)时把 Java 返回的中文原因原样抛出去, 比如"询价单不存在",
   这样模型和用户看到的是人话, 而不是一串英文报错
3. 结果太长会撑爆模型的上下文、回答变慢, 统一压到 4000 字以内并注明"已截断"

写工具时的标准两行:
    data = await call_java("GET", "/srm/inquiry/selectInquiryList", pageNum=1, pageSize=20)
    return to_text(data)

约定:
- GET 的多余关键字全部当查询参数(query string), 值为 None 的会被 httpx 自动丢掉
- POST/PUT 用 body= 传请求体
- 工具函数对外一律返回 str(JSON 字符串), 模型只吃字符串
- 业务失败一律抛 ApiError(项目自己的异常), 消息是给模型和用户看的中文
"""
import json  # 标准库: 把字典转成 JSON 字符串

from agent.context import get_token  # 项目内: 从请求上下文的小抽屉里取当前用户的 token
from core.exceptions import ApiError  # 项目内: 业务异常(消息就是给用户看的中文)
from core.java_client import java_get_async, java_post_async, java_put_async  # 项目内: 调 SpringBoot 的异步客户端

MAX_TEXT = 4000  # 单次工具结果给模型看的字面上限(超了上下文会爆, 回答变慢)


async def call_java(method: str, path: str, body: dict | None = None, **params) -> dict:
    """代当前用户调一次 SpringBoot 接口, 返回原始 JSON(字典)

    :param method: GET / POST / PUT(工具只会用到这三种, 不删数据)
    :param path: 接口路径, 如 "/srm/inquiry/selectInquiryList"
    :param body: POST/PUT 的请求体
    :param params: GET 的查询参数, 如 pageNum=1, pageSize=20, status="PUBLISHED"
    """
    token = get_token()  # 从请求上下文里取 token, 模型看不见它
    if not token:  # 抽屉是空的: 说明不是从对话接口进来的(比如脚本忘了 set_context)
        raise ApiError("缺少登录凭证, 请重新登录后再试")
    if method == "GET":  # 查询类接口: 参数都走查询串
        data = await java_get_async(path, token=token, **params)
    elif method == "POST":  # 新增/转换类接口: 参数走请求体
        data = await java_post_async(path, body=body, token=token)
    elif method == "PUT":  # 修改/状态流转类接口: 参数走请求体
        data = await java_put_async(path, body=body, token=token)
    else:  # 写错方法名属于代码 bug, 直接报出来, 别让它悄悄变成奇怪的行为
        raise ApiError(f"不支持的请求方式: {method}")
    if not isinstance(data, dict) or data.get("code") != 200:  # 两边约定 code=200 才算成功
        # 把 Java 的中文原因原样抛出去, 模型/用户看到的是"询价单不存在"这种能读懂的话
        raise ApiError((data.get("msg") if isinstance(data, dict) else None) or "接口调用失败")
    return data  # 返回原始字典: 写工具要读里面的单号/明细来拼摘要, 所以这里先不转字符串


def to_text(data) -> str:
    """把接口结果或本地汇总结果转成 JSON 字符串, 超过 4000 字就砍条数并注明已截断

    :param data: 字典/列表都行(分页结果是 {total, rows, ...} 这种字典)
    :return: 给模型看的 JSON 字符串
    """
    text = json.dumps(data, ensure_ascii=False, default=str)  # 保留中文; default=str 兜底日期等转不了的类型
    if len(text) <= MAX_TEXT:  # 没超限就是完整结果, 原样交出去
        return text
    if isinstance(data, dict) and isinstance(data.get("rows"), list) and data["rows"]:  # 分页列表: 砍条数最自然
        rows = data["rows"]  # 原始列表
        total = data.get("total", len(rows))  # 总条数: 截断后也要告诉模型"一共有多少条"
        average = max(1, len(text) // len(rows))  # 每条平均多少字(至少算1, 防止后面除零)
        keep = min(max(1, int(MAX_TEXT * 0.8) // average), len(rows))  # 按平均字数估算能放几条, 留20%余量给外层字段和提示
        while keep >= 1:  # 估算可能偏大, 再逐条收敛, 直到真的放得下
            text = json.dumps(
                {**data, "rows": rows[:keep], "note": f"共 {total} 条, 这里只列出前 {keep} 条(已截断)"},
                ensure_ascii=False, default=str,
            )
            if len(text) <= MAX_TEXT:  # 放得下就交付这一份
                return text
            keep -= 1  # 还是超长就再少一条
    # 兜底: 不是分页列表, 或者一条都放不下 -> 包成合法 JSON, 只留开头一段
    return json.dumps(
        {"note": f"结果过长(原 {len(text)} 字), 已截断, 只保留开头", "preview": text[:MAX_TEXT - 100]},
        ensure_ascii=False,
    )
