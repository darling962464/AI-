"""
会话存储: 所有和 ai_session / ai_message / ai_pending_action 三张表打交道的读写都放这里

三张表各管什么:
- ai_session: 一个会话, 就是左侧列表里的一行(标题 + 最后一句 + 条数)
- ai_message: 会话里的一条消息, 用户问一句、助手答一句各存一条
- ai_pending_action: 写工具生成的"待确认动作", 用户点确认后才真正去调 SpringBoot 执行

为什么每个方法都自己开关 SessionLocal:
这些读写散落在流式回答的过程中(开始存提问、结束存答复、工具落待确认动作),
跟着请求的数据库依赖走, 会在长连接里一直占着连接不还; 自己开、用完马上关最稳妥。

对外返回统一是 camelCase 字典(前端直接拿去渲染), 时间已转成 'yyyy-MM-dd HH:mm:ss'。
status 直接用数字: 0 待确认 / 1 已执行 / 2 已取消 / 3 执行失败。
所有查询、删除都带 user_id, 保证用户只能看到、只能删自己的数据。
"""
from datetime import datetime  # 标准库: 会话活跃时间/动作处理时间取当前时间
from uuid import uuid4  # 标准库: 生成随机会话ID

from langchain_core.messages import AIMessage, HumanMessage  # 第三方: 拼给智能体图看的消息对象
from sqlalchemy import delete, select, update  # 第三方: 查询/更新/删除语句

from core.common import insert_row, row_to_dict  # 项目内: 单行插入 + 数据库行转 camelCase 字典
from core.database import SessionLocal  # 项目内: 数据库会话工厂(自己开自己关)
from models.ai import AiMessage, AiPendingAction, AiSession  # 项目内: 三张表对应的 Python 类


# ==================== 会话 ====================

def create_session(user_id: int, title: str) -> str:
    """新建一个会话, 返回 32 位会话ID(之后提问、查历史都用它)"""
    session_id = uuid4().hex  # 32 位十六进制字符串, 不带横线, 正好塞进 varchar(64)
    now = datetime.now()  # 新建会话的创建/活跃时间就是同一时刻
    with SessionLocal() as db:  # 自己开一个数据库会话, 退出 with 自动 close
        # 单表单行插入, 复用通用方法(内部会提交)
        insert_row(db, AiSession, {  # 往会话表插一行
            "session_id": session_id,  # 主键: 后端生成
            "user_id": user_id,  # 归属用户: 列表和删除都按它过滤, 不给看别人的
            "title": (title or "")[:100],  # 标题(取提问前 20 字), 这里再按列宽 100 兜底截断
            "message_count": 0,  # 新会话还没有消息
            # 时间必须自己填: 不填的话 ORM 会显式插 NULL, 数据库的默认值不会生效
            "create_time": now,  # 创建时间
            "update_time": now,  # 最后活跃时间(会话列表按它倒序)
        })
    return session_id  # 服务层拿到它去存第一条提问


def list_sessions(user_id: int, limit: int = 50) -> list[dict]:
    """某个用户的会话列表, 按最后活跃时间倒序(最近聊过的排最上面)"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 按整张表的列来查(不是 select(AiSession)), 查出来是"列名->值"的行, row_to_dict 能直接转
        rows = db.execute(  # 执行查询
            select(AiSession.__table__)  # 查整张会话表(取到的是列名->值的行)
            .where(AiSession.user_id == user_id)  # 只看自己的会话
            .order_by(AiSession.update_time.desc())  # 最近活跃的排前面
            .limit(limit)  # 最多返回 limit 条, 防止列表越拉越长
        ).all()  # 执行查询, 取出全部结果行
        return [row_to_dict(row) for row in rows]  # 逐行转成前端要的 camelCase 字典


def delete_session(session_id: str, user_id: int) -> int:
    """删掉整个会话: 消息、待确认动作、会话本体一起删, 返回会话本体删了几行(0 表示不存在/不是他的)"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 先删子表: 这个会话下的全部消息
        db.execute(delete(AiMessage).where(AiMessage.session_id == session_id, AiMessage.user_id == user_id))
        # 再删子表: 这个会话下挂着的待确认动作(不删的话会留下点不了的孤儿卡片)
        db.execute(delete(AiPendingAction).where(AiPendingAction.session_id == session_id, AiPendingAction.user_id == user_id))
        # 最后删会话本体, 记下删除行数用于判断"删到没删到"
        result = db.execute(delete(AiSession).where(AiSession.session_id == session_id, AiSession.user_id == user_id))
        db.commit()  # 三条删除同一个事务: 中途出错整体回滚, 不会删一半
        return result.rowcount  # 0 说明该会话不存在, 或者不是这个用户的


# ==================== 消息 ====================

def append_message(session_id: str, user_id: int, role: str, content: str, trace: dict | None = None) -> dict:
    """往会话里追加一条消息, 顺手刷新会话的"最后一句/条数/活跃时间", 返回这条消息的字典"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 构造消息实体: 每一列都写清楚, 时间要自己填, 不填 ORM 会显式写 NULL
        message = AiMessage(
            session_id=session_id,  # 属于哪个会话
            user_id=user_id,  # 属于哪个用户
            role=role,  # user 用户问的 / assistant 助手答的
            content=content,  # 消息正文(Markdown 原文)
            trace=trace,  # 本轮调度与工具轨迹, 用户提问那条不传
            create_time=datetime.now(),  # 创建时间自己填, 数据库默认值在这不生效
        )
        db.add(message)  # 挂到本次事务里, 先不提交
        db.flush()  # 先写进数据库(不提交)拿到自增 message_id, 提交后还要用它查回整行
        # 会话行同步更新: 列表上显示的最后一句 + 条数 +1 + 最后活跃时间
        db.execute(
            update(AiSession)  # 要更新的是会话表
            .where(AiSession.session_id == session_id, AiSession.user_id == user_id)  # 只更新自己的会话
            .values(  # 要改的三列
                last_message=content[:255],  # 最后一句摘要: 列宽 255, 按宽度截断
                message_count=AiSession.message_count + 1,  # 条数在数据库里加一, 两个请求同时写也不会少算
                update_time=datetime.now(),  # 显式刷新活跃时间, 会话列表据此排序
            )
        )
        db.commit()  # 消息和会话两处改动一起提交, 要么都成要么都不成
        # 提交后把这一行查回来, 借 row_to_dict 转成前端要的 camelCase 字典(时间也统一成字符串)
        row = db.execute(select(AiMessage.__table__).where(AiMessage.message_id == message.message_id)).one()
        return row_to_dict(row)  # 带着 messageId/createTime 返回, 上层直接拿去拼响应


def list_messages(session_id: str, user_id: int, limit: int = 50) -> list[dict]:
    """某个会话的消息列表(最近 limit 条), 按时间正序返回, 前端从上往下渲染"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 先按 message_id 倒序取"最近的 limit 条"
        rows = db.execute(
            select(AiMessage.__table__)  # 查整张消息表
            .where(AiMessage.session_id == session_id, AiMessage.user_id == user_id)  # 只查自己会话里的消息
            .order_by(AiMessage.message_id.desc())  # 新的在前
            .limit(limit)  # 最多取 limit 条
        ).all()  # 执行查询, 取出结果行
        # 再翻转成正序(老的在前): 会话很长时截掉的是老消息, 最新的永远在
        return [row_to_dict(row) for row in reversed(rows)]  # 逐行转成 camelCase 字典后返回


def load_history(session_id: str, user_id: int, limit: int = 20) -> list:
    """给智能体图准备上下文: 最近 limit 条消息转成模型认识的消息对象"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 只要角色和正文: 轨迹是给前端画时间线的, 模型不需要看
        rows = db.execute(
            select(AiMessage.role, AiMessage.content)  # 只取角色和正文两列
            .where(AiMessage.session_id == session_id, AiMessage.user_id == user_id)  # 限定自己的会话
            .order_by(AiMessage.message_id.desc())  # 同样先取最近的
            .limit(limit)  # 最多 limit 条
        ).all()  # 执行查询, 取出结果行
    history = []  # 按时间正序往里放
    for role, content in reversed(rows):  # 倒序取出来的反过来遍历, 保证老的在前、新的在后
        if role == "user":  # 用户说的
            history.append(HumanMessage(content=content))  # 包成"人说的话"
        else:  # 剩下就是助手答的
            history.append(AIMessage(content=content))  # 包成"AI 说的话"
    return history  # 按时间正序的上下文列表, 直接喂给智能体图


# ==================== 待确认动作 ====================

def create_pending_action(session_id: str, user_id: int, action_code: str, title: str,
                          summary: str, params: dict) -> int:
    """写工具调它落一条待确认动作, 返回动作ID; 这里只插记录, 不执行任何业务写操作"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 构造一条待确认动作记录(只记"将来要做什么", 现在不执行)
        action = AiPendingAction(
            session_id=session_id,  # 属于哪个会话, 刷新后按会话把卡片找回来
            user_id=user_id,  # 属于哪个用户, 确认时只认自己的
            action_code=action_code,  # 动作编号: 6 选 1, 决定将来确认后执行哪个写操作
            title=title[:100],  # 卡片标题, 按列宽截断
            summary=summary[:500],  # 一句话影响说明, 按列宽截断
            params=params,  # 执行参数, 用户确认后原样交给 action_executor
            status=0,  # 0 = 待确认
            create_time=datetime.now(),  # 创建时间自己填, 否则 ORM 会把这一列写成 NULL
        )
        db.add(action)  # 挂事务
        db.flush()  # 先写进数据库(不提交)拿到自增 action_id
        db.commit()  # 提交, 前端刷新后也能重新看到这张卡片
        return action.action_id  # 服务层/工具拿它发 confirm 事件


def list_pending_actions(session_id: str, user_id: int) -> list[dict]:
    """某个会话里还没处理的确认卡片(刷新页面后重新渲染用), 只查 status=0"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 查这个会话下还没处理的动作
        rows = db.execute(
            select(AiPendingAction.__table__)  # 查整张待确认动作表
            .where(  # 三个条件一起筛
                AiPendingAction.session_id == session_id,  # 限定会话
                AiPendingAction.user_id == user_id,  # 限定用户
                AiPendingAction.status == 0,  # 只要还没处理的(已执行/已取消/失败的不用再弹)
            )
            .order_by(AiPendingAction.action_id.asc())  # 老动作排前面
        ).all()  # 执行查询, 取出结果行
        return [row_to_dict(row) for row in rows]  # 逐行转成 camelCase 字典后返回


def get_pending_action(action_id: int, user_id: int) -> dict | None:
    """按动作ID取一条待确认动作(只认自己的), 取不到返回 None"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 按动作ID + 归属人查这一条, 别人的查不出来
        row = db.execute(
            select(AiPendingAction.__table__)  # 查整张待确认动作表
            .where(AiPendingAction.action_id == action_id, AiPendingAction.user_id == user_id)  # 按动作ID + 归属人定位
        ).one_or_none()  # 最多一条, 没有就是 None
        return row_to_dict(row) if row else None  # 转成字典给确认接口判断状态


def mark_action(action_id: int, status: int, result: str | None = None) -> int:
    """把一条待确认动作改成"已执行/已取消/执行失败", 返回改了几行(0 表示早就处理过了)"""
    with SessionLocal() as db:  # 自己开数据库会话
        # 一条 UPDATE 同时改状态、结果摘要、处理时间
        rows = db.execute(
            update(AiPendingAction)  # 要更新的是待确认动作表
            .where(  # 定位条件
                AiPendingAction.action_id == action_id,  # 指定动作
                AiPendingAction.status == 0,  # 只在"待确认"上改: 重复点击第二次改不到, 天然防重复执行
            )
            .values(  # 要改的三列
                status=status,  # 1 已执行 / 2 已取消 / 3 执行失败
                result=result[:500] if result else None,  # 结果摘要按列宽截断, 没传就留空
                handle_time=datetime.now(),  # 记下处理时间
            )
        )
        db.commit()  # 提交
        return rows.rowcount  # 0 说明这条动作已经被处理过了
