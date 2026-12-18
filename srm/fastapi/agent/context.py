"""
请求上下文: 每次对话请求专属的"小抽屉"

这个文件只干一件事: 把 token / 用户ID / 会话ID 存进 ContextVar标准库: 上下文变量(按协程/请求隔离的全局变量), 让同一次请求里的
所有代码(服务层、工具层)都能随手拿到, 而不用一层层往下传。

为什么不把这些直接做成 AI 工具的参数?
工具的参数是"模型决定传什么"的, 把用户 token 摆在模型面前等于把登录凭证写进对话里:
模型可能记错、编造, 也可能被提示词注入套出来。所以凭证只放抽屉里, 模型完全看不见。

ContextVar 是按"执行上下文"隔离的: 多个用户同时对话, 各拿各的那一份, 不会串;
每个请求由 Starlette 独立开一个 task, 请求结束抽屉随之销毁, 所以用完不需要手动清理。

读写约定(后续步骤照此执行):
- 写: 只在 services/ai_service.py 的 chat_stream 进门时调一次 set_context
- 读: agent/tools/base.py 用 get_token() 取 token 透传给 SpringBoot;
      工具里需要判断"这条记录归谁/属于哪个会话"时用 get_user_id() / get_session_id()
"""
from contextvars import ContextVar  # 标准库: 上下文变量(按协程/请求隔离的全局变量)

_token: ContextVar[str] = ContextVar("ai_token", default="")  # 当前请求的用户 token(调 SpringBoot 时放请求头)
_user_id: ContextVar[int | None] = ContextVar("ai_user_id", default=None)  # 当前请求的用户ID(会话/待确认动作的归属)
_session_id: ContextVar[str] = ContextVar("ai_session_id", default="")  # 当前请求的会话ID(写消息、落待确认动作时带上)


def set_context(token: str, user_id: int, session_id: str) -> None:
    """进入一次对话请求时设置三样东西(服务层调一次, 后面全链路只读)"""
    _token.set(token)  # 用户 token: 工具调 SpringBoot 需要登录的接口时原样透传
    _user_id.set(user_id)  # 用户ID: 查会话、写待确认动作都要限定"是谁的"
    _session_id.set(session_id)  # 会话ID: 待确认动作要记住自己属于哪个会话


def get_token() -> str:
    """取当前请求的用户 token(工具调 SpringBoot 时带在请求头里)"""
    return _token.get()  # 没设置过时返回默认空串, SpringBoot 会按未登录返回 401, 不会误放行


def get_user_id() -> int | None:
    """取当前请求的用户ID(查自己的会话、给自己落待确认动作)"""
    return _user_id.get()  # 没设置过时返回 None, 调用方据此判断上下文缺失


def get_session_id() -> str:
    """取当前请求的会话ID(待确认动作要记住属于哪个会话)"""
    return _session_id.get()  # 没设置过时返回默认空串
