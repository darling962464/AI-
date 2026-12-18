"""
AI 三张表的 Python 影子：会话 / 消息 / 待确认动作

这里只做"表结构 -> Python 类"的搬运，列名、类型、可空性跟
以后改表结构，必须先把 SQL 改了，再回来同步这个文件，否则查出来的字段会对不上。

真正的读写方法不写在这里，统一放 agent/session_store.py。
"""
# 标准库: 日期时间类型(create_time 等列的取值类型)
from datetime import datetime

# 第三方: SQLAlchemy 列类型 + ORM 映射声明方式
from sqlalchemy import JSON, BigInteger, DateTime, Integer, SmallInteger, String, Text
from sqlalchemy.orm import Mapped, mapped_column

# 项目内: 所有 ORM 实体共用的基类
from core.database import Base


class AiSession(Base):
    """AI 会话: 管理端左侧会话列表的一行, 一个会话里装多轮问答"""

    __tablename__ = "ai_session"  # 对应建表 SQL 里的表名

    session_id: Mapped[str] = mapped_column(String(64), primary_key=True)  # 会话ID: 后端生成的 32 位 uuid, 主键
    user_id: Mapped[int] = mapped_column(Integer, nullable=False)  # 所属用户ID: 查/删会话都按它过滤, 不让看到别人的
    title: Mapped[str] = mapped_column(String(100), nullable=False, default="")  # 会话标题: 取第一条提问的前 20 字
    last_message: Mapped[str | None] = mapped_column(String(255), nullable=True)  # 最后一条消息摘要: 会话列表里显示
    message_count: Mapped[int] = mapped_column(Integer, nullable=False, default=0)  # 消息条数: 每插一条消息 +1
    create_time: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)  # 创建时间: 不传值时由数据库 CURRENT_TIMESTAMP 填
    update_time: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)  # 最后活跃时间: 数据库 ON UPDATE 自动刷新


class AiMessage(Base):
    """AI 对话消息: 一问一答的正文, 外加本轮调度与工具调用轨迹"""

    __tablename__ = "ai_message"  # 对应建表 SQL 里的表名

    message_id: Mapped[int] = mapped_column(BigInteger, primary_key=True, autoincrement=True)  # 消息ID: 自增主键
    session_id: Mapped[str] = mapped_column(String(64), nullable=False)  # 所属会话: 按它把消息串成一段对话
    user_id: Mapped[int] = mapped_column(Integer, nullable=False)  # 所属用户: 今后按人清理时用
    role: Mapped[str] = mapped_column(String(16), nullable=False)  # 角色: user 是用户问的, assistant 是助手答的
    content: Mapped[str] = mapped_column(Text, nullable=False)  # 消息正文: 存 Markdown 原文(对应 mediumtext), 前端渲染
    trace: Mapped[dict | None] = mapped_column(JSON, nullable=True)  # 本轮轨迹: 派了哪些专家、调了哪些工具, 刷新后重画时间线
    create_time: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)  # 创建时间: 数据库默认填当前时间


class AiPendingAction(Base):
    """AI 待确认的写操作: 写工具只落这张表, 用户点确认后才真正调 SpringBoot 执行

    action_code 只有 6 个固定取值, 与写工具名、SSE confirm 事件的 action 完全一致:
    submit_purchase_requirement 提交采购申请 / convert_requirement_to_inquiry 申请转询价 /
    publish_inquiry 发布询价 / award_inquiry 询价定标 /
    convert_inquiry_to_order 询价转订单 / submit_purchase_order 提交采购订单
    """

    __tablename__ = "ai_pending_action"  # 对应建表 SQL 里的表名

    action_id: Mapped[int] = mapped_column(BigInteger, primary_key=True, autoincrement=True)  # 待确认动作ID: 自增主键
    session_id: Mapped[str] = mapped_column(String(64), nullable=False)  # 所属会话: 刷新后按会话把确认卡片找回来
    user_id: Mapped[int] = mapped_column(Integer, nullable=False)  # 所属用户: 确认时只认自己的动作
    action_code: Mapped[str] = mapped_column(String(50), nullable=False)  # 动作编号: 6 选 1, 决定确认后执行哪个写操作
    title: Mapped[str] = mapped_column(String(100), nullable=False)  # 卡片标题: 给人看的, 如"发布询价单 XJ2026001"
    summary: Mapped[str] = mapped_column(String(500), nullable=False)  # 一句话影响说明: 如"发布后进入报价中, 供应商可报价"
    params: Mapped[dict] = mapped_column(JSON, nullable=False)  # 执行参数: 用户确认后原样交给 action_executor
    status: Mapped[int] = mapped_column(SmallInteger, nullable=False, default=0)  # 状态: 0 待确认 / 1 已执行 / 2 已取消 / 3 执行失败
    result: Mapped[str | None] = mapped_column(String(500), nullable=True)  # 执行结果摘要: 成功记单号, 失败记原因
    create_time: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)  # 创建时间: 数据库默认填当前时间
    handle_time: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)  # 确认或取消时间: 处理时写回
