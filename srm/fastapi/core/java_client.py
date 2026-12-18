"""
SpringBoot 服务调用客户端

本项目的"双后端"架构:
- SpringBoot(8080): 主后端, 负责认证/业务逻辑/数据库操作
- FastAPI(8000): Python后端, 负责AI/数据分析等Python生态擅长的事情

本模块是 FastAPI 调用 SpringBoot 的"专线电话", 与 Java 侧
RestClientConfig 中的 pythonRestClient 正好对称:
- SpringBoot -> FastAPI: RestClient(pythonRestClient Bean)
- FastAPI -> SpringBoot: httpx.Client(本模块)

服务地址来自 .env 的 SPRINGBOOT_API(见 core/config.py)

两个版本, 按调用方是"同步还是异步"来选:
- 同步版 java_get/java_post/java_put/java_delete: 给现有的普通路由用
- 异步版 java_get_async/java_post_async/java_put_async: 给 AI 工具层用,
  AI 工具跑在事件循环里, 用同步客户端会把事件循环卡住, SSE 流式输出就会一顿一顿
"""
import httpx  # 第三方: HTTP客户端(已在 requirements.txt 中, FastAPI 官方推荐)

from core.config import settings  # 项目内: 配置(SpringBoot 服务地址)
from core.exceptions import ApiError  # 项目内: 业务异常(返回 HTTP 500 + {code:500, msg})

# 模块级单例: 全项目复用同一个连接池, 不要每次调用都新建
_client = httpx.Client(
    base_url=settings.springboot_api,  # SpringBoot 服务地址(如 http://localhost:8080)
    timeout=5.0,  # 超时5秒: 与 Java 侧 RestClient 的3s/10s同思路, 防止对方卡死拖住请求线程
)

# 异步版单例: 给 AI 工具层用(工具全是 async 的), 同样全项目复用这一个
_async_client = httpx.AsyncClient(
    base_url=settings.springboot_api,  # SpringBoot 服务地址(与同步版同一个地址)
    timeout=10.0,  # 超时10秒: 比同步版宽一点, AI 工具常是"先查详情再拼摘要", 多留点余量
)


def java_get(path: str, token: str | None = None, **params) -> dict:
    """GET 调用 SpringBoot 接口

    :param path: 接口路径, 如 "/user/list"
    :param token: 用户token; 调需要登录的接口时必须透传(见 core/deps.py 的 get_current_token), 公开接口传None
    :param params: 查询参数(query string), 如 pageNum=1, pageSize=10
    :return: SpringBoot 返回的 JSON(两边响应结构一致: {code, msg, ...})
    """
    return _request("GET", path, token=token, params=params or None)  # params为空时不带查询串


def java_post(path: str, body: dict | None = None, token: str | None = None) -> dict:
    """POST 调用 SpringBoot 接口

    :param path: 接口路径, 如 "/login"
    :param body: 请求体(自动序列化为JSON)
    :param token: 用户token; 调需要登录的接口时必须透传, 公开接口传None
    :return: SpringBoot 返回的 JSON
    """
    return _request("POST", path, token=token, json=body)  # json=body 由 httpx 自动转 JSON


def java_put(path: str, body: dict | None = None, token: str | None = None) -> dict:
    """PUT 调用 SpringBoot 接口(对应项目的修改类接口)

    :param path: 接口路径, 如 "/system/user/updateUser"
    :param body: 请求体(自动序列化为JSON)
    :param token: 用户token; 调需要登录的接口时必须透传, 公开接口传None
    :return: SpringBoot 返回的 JSON
    """
    return _request("PUT", path, token=token, json=body)  # SpringBoot 的修改接口是 PUT + JSON 体


def java_delete(path: str, token: str | None = None, **params) -> dict:
    """DELETE 调用 SpringBoot 接口(对应项目的删除类接口)

    :param path: 接口路径, 如 "/system/user/deleteUserByUserIds/1,2"(删除接口通常是路径参数)
    :param token: 用户token; 调需要登录的接口时必须透传, 公开接口传None
    :param params: 查询参数(query string), 一般不需要
    :return: SpringBoot 返回的 JSON
    """
    return _request("DELETE", path, token=token, params=params or None)  # params为空时不带查询串


def _request(method: str, path: str, token: str | None, **kwargs) -> dict:
    """统一发送请求并处理错误(内部方法)"""
    headers: dict[str, str] = {}  # 请求头
    if token:  # 有token就带上: SpringBoot 的 JwtAuthenticationTokenFilter 靠它完成认证
        headers["Authorization"] = f"Bearer {token}"
    try:
        resp = _client.request(method, path, headers=headers, **kwargs)  # 发送HTTP请求
    except httpx.RequestError as e:  # 连不上/超时等网络层错误
        raise ApiError(f"SpringBoot 服务调用失败: {e}")  # 转业务异常(HTTP 500 + {code:500, msg})
    try:
        return resp.json()  # 解析JSON(两边结构一致, 不用转模型, 直接透传)
    except ValueError:  # 对方返回的不是JSON(如极端的过滤器层错误页)
        raise ApiError(f"SpringBoot 服务返回非JSON: HTTP {resp.status_code}")


# ==================== 异步版(给 AI 工具层用) ====================

async def java_get_async(path: str, token: str | None = None, **params) -> dict:
    """GET 调用 SpringBoot 接口(异步版, AI 工具层专用)

    :param path: 接口路径, 如 "/srm/supplier/selectSupplierList"
    :param token: 用户token; 调需要登录的接口时必须透传, 公开接口传None
    :param params: 查询参数(query string), 如 pageNum=1, pageSize=10
    :return: SpringBoot 返回的 JSON(两边响应结构一致: {code, msg, ...})
    """
    return await _request_async("GET", path, token=token, params=params or None)  # params为空时不带查询串


async def java_post_async(path: str, body: dict | None = None, token: str | None = None) -> dict:
    """POST 调用 SpringBoot 接口(异步版, AI 工具层专用)

    :param path: 接口路径, 如 "/srm/inquiry/convertInquiry"
    :param body: 请求体(自动序列化为JSON)
    :param token: 用户token; 调需要登录的接口时必须透传, 公开接口传None
    :return: SpringBoot 返回的 JSON
    """
    return await _request_async("POST", path, token=token, json=body)  # json=body 由 httpx 自动转 JSON


async def java_put_async(path: str, body: dict | None = None, token: str | None = None) -> dict:
    """PUT 调用 SpringBoot 接口(异步版, AI 工具层专用)

    :param path: 接口路径, 如 "/srm/inquiry/publishInquiry/1"
    :param body: 请求体(自动序列化为JSON), 不用传参的接口可以不传
    :param token: 用户token; 调需要登录的接口时必须透传, 公开接口传None
    :return: SpringBoot 返回的 JSON
    """
    return await _request_async("PUT", path, token=token, json=body)  # SpringBoot 的修改接口是 PUT + JSON 体


async def _request_async(method: str, path: str, token: str | None, **kwargs) -> dict:
    """异步版统一发送请求并处理错误(内部方法, 逻辑与 _request 一一对应)"""
    headers: dict[str, str] = {}  # 请求头
    if token:  # 有token就带上: SpringBoot 的 JwtAuthenticationTokenFilter 靠它完成认证
        headers["Authorization"] = f"Bearer {token}"
    try:
        resp = await _async_client.request(method, path, headers=headers, **kwargs)  # 等待HTTP响应(不阻塞事件循环)
    except httpx.TimeoutException:  # 对方太久没回: 多半是后端自己卡住了
        raise ApiError("SpringBoot 后端服务响应超时, 请稍后再试")  # 全中文一句话, 不再把 httpx 的英文原文甩给用户
    except httpx.RequestError:  # 连不上: 最常见就是 8080 根本没启动
        raise ApiError("SpringBoot 后端服务连不上, 请确认 8080 端口的后端已启动后再试")  # 转业务异常: 模型和用户都能读懂
    try:
        return resp.json()  # 解析JSON(两边结构一致, 不用转模型, 直接透传)
    except ValueError:  # 对方返回的不是JSON(如极端的过滤器层错误页)
        raise ApiError(f"SpringBoot 服务返回非JSON: HTTP {resp.status_code}")
