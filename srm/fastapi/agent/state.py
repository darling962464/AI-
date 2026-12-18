"""
智能体图的状态与调度常量: 图和节点之间传递的那块"留言板"

一次提问在图里怎么走:
START -> supervisor(总控选路) -> 一位专家 -> 回 supervisor -> ... -> respond(汇总作答) -> END
5 个专家: sourcing 寻源询价 / supplier 供应商物料 / fulfillment 履约交付 / analysis 数据分析 / action 流程办理

AgentState 是每一站都能读写的留言板, 现在只放两样:
- messages: 给模型看的上下文(用户提问 + 各专家结论), 用 add_messages 按条追加, 不整体覆盖;
- visited: 本轮已经派过哪些专家, 总控靠它判断"是不是该收尾了"(最多派 4 次), 每次新输入都重置成空列表。

RouteDecision 是总控选路的输出格式: 让模型按固定字段回答"下一位派谁", 配合 with_structured_output 使用,
模型就不会自由发挥返回一段程序没法解析的话。

EXPERT_NAMES / AGENT_LABELS 是专家名单的唯一出处:
- graph.py 照着 EXPERT_NAMES 挂节点、连"回 supervisor"的边;
- AGENT_LABELS 给前端时间线显示中文岗位名;
改专家名只改这一个文件, 别处一律从这里 import。
"""
from typing import Annotated, Literal, TypedDict  # 标准库: 声明状态字段类型 / 限定路由可选值

from langchain_core.messages import AnyMessage  # 第三方: 对话消息的基类(用户消息、助手消息都算)
from langgraph.graph.message import add_messages  # 第三方: messages 字段的合并规则(按条追加, 不整体覆盖)
from pydantic import BaseModel  # 第三方: 路由决策的字段约束(结构化输出靠它)


# 5 个专家的英文名: 节点名、路由取值、前端事件里的 agent 字段都用它, 顺序固定别乱调
EXPERT_NAMES = ("sourcing", "supplier", "fulfillment", "analysis", "action")

# 专家英文名 -> 中文岗位名: 前端时间线、回答里指代专家时都显示中文
# 5 个中文名必须和 prompts.py 里每段提示词的第一句一致, 改一边就要同步另一边
AGENT_LABELS = {
    "sourcing": "寻源询价专家",
    "supplier": "供应商物料专家",
    "fulfillment": "履约交付专家",
    "analysis": "数据分析专家",
    "action": "流程办理专家",
    "respond": "答复汇总",  # 收尾节点不是专家, 但总控选它时时间线也要显示一行, 放进来免得取不到名字
}


class AgentState(TypedDict):
    """图里所有节点共用的留言板: 总控读它选路, 专家往上写结论, 汇总节点拿它作答"""

    messages: Annotated[list[AnyMessage], add_messages]  # 给模型看的上下文: 用户提问 + 各专家结论, 按条追加
    visited: list[str]  # 本轮已调度的专家英文名; 每次新输入都重置为空列表, 总控数它控制轮次


class RouteDecision(BaseModel):
    """总控选路的输出格式: 只回答"下一位派谁、为什么", 不写任何给用户看的答复正文"""

    next_agent: Literal["sourcing", "supplier", "fulfillment", "analysis", "action", "respond"]  # 下一位派给谁
    reason: str  # 一句话说明为什么派给它, 会显示在前端时间线上
