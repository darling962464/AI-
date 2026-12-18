"""
AI 智能助手接口

这个文件很薄: 拆请求体 -> 拿登录用户和原始 token -> 调 services/ai_service.py -> 套成前端认识的响应。
真正的活儿(跑图、流式吐字、写确认卡片、落库)全在服务层, 所以这里不写任何业务逻辑。

6 个接口分三类:
- 一问一答: POST /ai/chat/stream 边跑边推事件(SSE), POST /ai/chat/confirm 处理确认卡片;
- 查和删:   会话列表、会话消息、删会话, 都是普通 JSON;
- 外加 GET /ai/health: 换模型后先看这里, 确认用的是哪家、哪个模型、连的哪个地址。

为什么流式用 EventSourceResponse:
它把我们 yield 的每一帧按 SSE 规矩写成 "data: xxx" + 一个空行, 前端 fetch 拿到的是边收边读的流,
不用等整段回答生成完才显示 —— 页面上那个打字机效果就是从这里来的。
X-Accel-Buffering: no 是给 Nginx 看的: 别攒够一大块再转发, 否则字会一顿一顿地冒出来。

为什么每帧只有 data, 不带 event 名:
帧里的 JSON 自己带 type 字段(session/route/tool_start/tool_end/token/confirm/error/done),
前端手写的解析只认 data 行, 两边约定就这一条, 少写一层名字不容易对不上。

为什么所有接口都要 AuthDep:
AI 的会话、消息、确认卡片都按用户隔离, 工具调 SpringBoot 还要透传用户自己的 token,
所以进门先把"谁在操作 + 原始 token"一次拿齐, 没登录直接 401。
"""
import json  # 标准库: 把事件字典转成一行 JSON, 塞进 SSE 帧
from collections.abc import AsyncGenerator  # 标准库: 异步生成器类型标注(边跑边吐帧)

from fastapi import APIRouter  # FastAPI: 路由器
from pydantic import BaseModel, Field  # 第三方: 请求体模型 + 字段约束
from sse_starlette.sse import EventSourceResponse  # 第三方: SSE 响应(自动按 data: 格式写帧)

from core.config import settings  # 项目内: 配置(健康检查要知道用的哪家模型、连的哪个地址)
from core.deps import AuthDep  # 项目内: 一次拿齐登录用户 + 原始 token
from core.exceptions import AuthError  # 项目内: 认证失败异常(token 里没有用户ID时用)
from core.response import ajax_success, ajax_success_data  # 项目内: 统一响应结构
from services.ai_service import (  # 项目内: AI 业务层(所有活儿都在里面)
    chat_stream,  # 跑一轮对话, 一边跑一边吐事件
    confirm_action,  # 处理一张确认卡片(确认才真正去调 SpringBoot)
    list_messages,  # 取会话消息 + 还没处理的卡片
    list_sessions,  # 取当前用户的会话列表
    remove_session,  # 删掉整个会话(消息、卡片、会话本体)
)

router = APIRouter(prefix="/ai", tags=["ai"])  # 模块路由器: 下面写的路径都自带 /ai 前缀


class ChatBody(BaseModel):
    """一轮对话的请求体"""

    message: str = Field(..., min_length=1, max_length=4000)  # 用户提问(必填, 太长直接挡掉省调用费)
    sessionId: str | None = Field(None, max_length=64)  # 接着聊的会话ID; 不传就是新开一个会话


class ConfirmBody(BaseModel):
    """确认卡片的请求体"""

    actionId: int = Field(..., ge=1)  # 卡片ID(ai_pending_action 的主键)
    approved: bool  # True 确认执行 / False 取消
    note: str | None = Field(None, max_length=500)  # 用户顺手写的备注, 长度和结果列宽 500 对齐


@router.post("/chat/stream")  # 流式对话(SSE): 一边跑图一边把事件推给前端
async def chat(body: ChatBody, auth: AuthDep):
    """跑一轮对话, 边跑边推事件

    前端按事件类型分别处理: session 换会话ID、route/tool_* 画时间线、token 追加正文、confirm 弹确认卡片
    """
    user_id = auth.login_user.userId  # 会话、消息、卡片的归属人
    if not user_id:  # token 里没有用户ID(老 token 或签发异常): 别拿 None 去写库, 让他重新登录
        raise AuthError("登录用户信息不完整, 请重新登录")

    async def frames() -> AsyncGenerator[dict, None]:  # 把业务层吐的事件字典逐个包成 SSE 帧
        # 服务层已经处理好空提问、异常兜底(error 后补 done), 这里只管转发, 不重复兜底
        async for event in chat_stream(body.message, auth.token, user_id, body.sessionId):  # 跑图, 收一条转一条
            yield {"data": json.dumps(event, ensure_ascii=False)}  # 一帧一行 JSON; 中文原样输出, 不转成 \uXXXX

    return EventSourceResponse(  # 边收边发的流式响应
        frames(),  # 上面那个异步生成器
        headers={"X-Accel-Buffering": "no"},  # 告诉 Nginx 别缓冲: 缓冲了打字机效果就变成一段一段蹦
    )


@router.post("/chat/confirm")  # 确认卡片(普通 JSON, 不是流式)
async def confirm(body: ConfirmBody, auth: AuthDep):
    """处理一张确认卡片: 确认才真正去调 SpringBoot 执行, 取消只改卡片状态

    返回新写的那条助手消息(前端直接追加到对话里) + 处理结果状态
    """
    user_id = auth.login_user.userId  # 只能处理自己的卡片
    # 业务层负责: 只认 status=0(重复点击第二次会报"已处理")、确认/取消分支、成败都写一条助手消息
    result = await confirm_action(body.actionId, body.approved, body.note, user_id, auth.token)
    return ajax_success_data(result)  # {code, msg, data:{message, status}}


@router.get("/sessions")  # 会话列表(页面左侧那一栏)
def sessions(auth: AuthDep):
    """当前用户的会话列表, 最近聊过的排在最上面"""
    return ajax_success_data(list_sessions(auth.login_user.userId), "查询会话列表成功")  # 时间已经转成字符串, 前端直接渲染


@router.get("/sessions/{session_id}/messages")  # 某个会话的全部消息
def messages(session_id: str, auth: AuthDep):
    """某个会话的消息 + 还没处理的确认卡片(刷新页面后重新画卡片用)"""
    # 消息和卡片都带 user_id 过滤: 别人的会话ID就算猜到了也查不出东西
    return ajax_success_data(list_messages(session_id, auth.login_user.userId))


@router.delete("/sessions/{session_id}")  # 删掉整个会话
def delete_session(session_id: str, auth: AuthDep):
    """删掉整个会话(消息、卡片、会话本体一起删)"""
    remove_session(session_id, auth.login_user.userId)  # 删不到会抛 ApiError("会话不存在或已被删除")
    return ajax_success("会话已删除")  # 走到这里说明真删到了, 前端把左侧那一行去掉即可


@router.get("/health")  # 模型体检: 换模型后先看这里
def health(auth: AuthDep):  # auth 只是为了让这个接口也走一遍登录校验, 响应里用不到
    """当前用的模型配置(故意不返回 key): 换完 .env 重启, 先核对这里三行对不对"""
    return ajax_success_data(
        {
            "provider": settings.llm_provider,  # 厂商: deepseek/openai/qwen/zhipu/ollama
            "model": settings.llm_model,  # 模型名: 如 deepseek-flash
            "baseUrl": settings.llm_api_base,  # 接口地址: 填错了就是这里能看出来
        },
        "AI 服务配置正常",
    )
