"""
AI 服务层: SSE 对话流、写操作确认、会话查询, 全部业务方法都在这一个文件里

路由层(routers/ai.py)只干三件小事: 拆请求体、拿登录用户和 token、把这里吐出来的东西套成响应;
真正的活儿全在这里, 所以这个文件是"AI 助手"整套功能的中枢。

一次提问怎么走(chat_stream):
1. 没有会话就先建一个, 标题定成提问的前 20 个字, 让左侧列表有个能认出来的名字;
2. 把提问存进 ai_message, 再把最近 20 条消息读出来当上下文;
3. 把 token / 用户ID / 会话ID 放进请求上下文的小抽屉(工具靠它去调 SpringBoot、写确认卡片);
4. 跑智能体图, 把图里冒出来的东西翻成前端认识的几种事件, 边跑边推;
5. 跑完把这一轮的完整答复和轨迹(派了谁、调了什么工具)存回数据库。

为什么跑图必须带 subgraphs=True:
5 位专家都是 create_agent 现搭的小图, 写工具(生成确认卡片)是在小图内部往前端推事件的。
LangGraph 默认只转发最外层图节点推的事件, 不开 subgraphs 就收不到卡片的 confirm 事件(步骤 24 实测过)。
开了以后每次拿到的是三元组 (namespace, mode, chunk): namespace 说明"这条事件来自哪层小图",
咱们不按层级过滤, 只按 mode 和事件类型挑, 所以 namespace 拿到就丢掉(用下划线开头表示不用它)。

事件从哪来(mode 三选一):
- messages: 模型一个字一个字吐出来的文本。只放行"汇总节点"(respond)的,
  专家干活时的输出是素材(工具参数、中间结论), 不该直接给用户看;
- custom:   节点/工具主动推的事件。route(派了哪位专家) 和 confirm(确认卡片) 都从这里来, 原样转给前端;
- updates:  每个节点干完后写回留言板的内容。从这里翻出"调了哪个工具、结果如何", 做成时间线。

为什么更新模式要按 tool_call_id 去重:
专家小图干完会把整段消息(含工具调用和工具返回)一并交回父图, 父图再原样报一次 update;
不去重的话同一个工具会在时间线上出现两遍。用调用ID记"说过的不再说", 两边报几次都只显示一条。

为什么出错也要补一个 done 事件:
前端靠 done 解锁输入框、收起"正在查询"的提示; 只发 error 不发 done, 页面就会一直转圈。
出错这一轮不写助手消息: 没生成完整答复, 存一句错误提示只会让历史里多一条没法看的内容。
错误文案分两类: 业务异常(ApiError)本来就是中文, 原样发出去; 模型侧的异常按类型翻成中文提示,
再截断后面的原始报错, 免得把一整段英文响应糊到页面上。

什么时候写 ContextVar:
只在 chat_stream 进门时写一次(上下文.py 里约好的规矩), 工具/写卡片全链路只读;
确认接口是用户点按钮新发的一个独立请求, 没有这套抽屉, 所以它的 token 是一个参数一个参数往下传的。
"""
from collections.abc import AsyncGenerator  # 标准库: 异步生成器的类型标注(边跑边往前端吐事件)

from langchain_core.messages import AIMessage, ToolMessage  # 第三方: 两种消息(模型说的 / 工具返回的), 靠它们翻出时间线

from agent.action_executor import execute_action  # 项目内: 用户点确认后真正去调 SpringBoot 写接口的执行器
from agent.context import set_context  # 项目内: 把 token / 用户ID / 会话ID 放进当前请求的"小抽屉"
from agent.graph import get_graph  # 项目内: 取那张"总控 + 5 位专家"的图(第一次用到才编译)
from agent.session_store import (  # 项目内: 三张表的全部读写方法
    append_message,  # 追加一条消息(顺手刷新会话的最后一句/条数/活跃时间)
    create_session,  # 新建会话, 返回 32 位会话ID
    delete_session,  # 消息、卡片、会话本体一起删
    get_pending_action,  # 按动作ID取一张待确认卡片(只认自己的)
    list_messages as fetch_messages,  # 取会话消息(本文件也有 list_messages, 起个别名免得撞车)
    list_pending_actions,  # 取会话里还没处理的确认卡片(status=0)
    list_sessions as fetch_sessions,  # 取会话列表(同上, 起别名)
    load_history,  # 取最近若干条消息, 转成模型认识的消息对象
    mark_action,  # 把卡片改成已执行/已取消/执行失败
)
from core.exceptions import ApiError  # 项目内: 业务异常(消息就是给用户看的中文)


# 工具英文名 -> 时间线上显示的中文短名
# 只影响前端"调用了什么"那一行字, 少一条也不会出错(取不到就显示英文名), 但补全了对用户可读性差别很大
TOOL_LABELS = {
    # 寻源询价专家的 6 个只读工具
    "query_purchase_requirements": "查采购申请列表",
    "get_purchase_requirement": "查采购申请详情",
    "query_inquiries": "查询价单列表",
    "get_inquiry": "查询价单详情",
    "get_quotation_comparison": "查比价结果",
    "query_quotations": "查各供应商报价",
    # 供应商物料专家的 5 个只读工具
    "query_suppliers": "查供应商列表",
    "get_supplier": "查供应商详情",
    "get_supplier_files": "查供应商资质附件",
    "query_materials": "查物料列表",
    "query_price_list": "查采购价目",
    # 履约交付专家的 6 个只读工具
    "query_orders": "查采购订单列表",
    "get_order": "查采购订单详情",
    "query_contracts": "查合同列表",
    "get_contract": "查合同详情",
    "query_receipts": "查收货单列表",
    "list_receivable_orders": "查可收货订单",
    # 数据分析专家的 4 个统计工具
    "count_inquiries_by_status": "询价状态统计",
    "rank_suppliers_by_award": "供应商中标排名",
    "summarize_order_amount": "订单金额汇总",
    "count_pending_approvals": "待审批数量统计",
    # 流程办理专家的 6 个写工具(只生成待确认卡片, 不直接改数据)
    "submit_purchase_requirement": "提交采购申请",
    "convert_requirement_to_inquiry": "申请转询价",
    "publish_inquiry": "发布询价",
    "award_inquiry": "询价定标",
    "convert_inquiry_to_order": "询价转订单",
    "submit_purchase_order": "提交采购订单",
}


async def chat_stream(
    message: str,  # 用户这一句提问
    token: str,  # 当前登录用户的 token: 工具调 SpringBoot 时透传
    user_id: int,  # 当前用户ID: 会话和卡片都按它归属
    session_id: str | None = None,  # 接着聊的会话ID; 新对话传空, 由这里建
) -> AsyncGenerator[dict, None]:
    """跑一轮对话: 一路推事件(会话/选路/工具/正文/卡片), 结束后把答复和轨迹存库

    :param message: 用户提问原文
    :param token: 用户 token, 放进请求上下文供工具透传
    :param user_id: 用户ID, 会话/消息/卡片的归属人
    :param session_id: 为空表示新开一个会话
    """
    text = (message or "").strip()  # 去掉首尾空白: 只发几个空格不值得去跑一遍图(时间和费用都白花)
    if not text:  # 空提问没有可跑的内容, 直接告诉前端
        yield {"type": "error", "msg": "请先输入你想问的内容"}  # 事件: 出错
        yield {"type": "done"}  # 事件: 本轮结束(前端据此解锁输入框)
        return  # 后面的事一律不做

    title = text[:20]  # 会话标题: 提问的前 20 个字, 左侧列表里够认出来就行
    if not session_id:  # 新对话: 先建一个会话, 拿到 32 位会话ID
        session_id = create_session(user_id, title)  # 建会话(标题按列宽截断), 返回 session_id
        yield {"type": "session", "sessionId": session_id, "title": title}  # 事件: 告诉前端新会话的ID和标题

    append_message(session_id, user_id, "user", text)  # 先把提问存库: 哪怕后面模型出错, 用户也看得见自己问过什么
    history = load_history(session_id, user_id, 20)  # 最近 20 条(已经包含刚存的这句提问), 直接当图的输入
    set_context(token, user_id, session_id)  # 三样东西放进"小抽屉": 工具、写卡片都从这里取

    answer_parts = []  # 汇总节点吐出来的文字, 一小段一小段往里拼
    trace_events = []  # 这一轮的轨迹(选路 + 工具调用), 结束后存进 ai_message.trace
    started_calls = set()  # 已经报过"工具开始"的调用ID: 父图子图各报一次, 靠它去重
    ended_calls = set()  # 已经报过"工具结束"的调用ID, 同上
    final_answer = ""  # 兜底正文: 万一一个 token 都没收到, 用汇总节点写回的那条完整消息

    # 前端断开连接、或用户点"停止生成"时, 框架会把 CancelledError 抛进这个生成器;
    # 它不属于 Exception, 所以不会走到下面的错误兜底, 也不会写半截助手消息:
    # 本轮提问已经入库, 下次提问照常, 这里不用特殊处理。
    try:  # 跑图全程兜住异常: 任何一步失败都要让前端收到 error + done, 不能一直转圈
        graph = get_graph()  # 第一次调用才真正装配编译; 没配好模型 key 时这里就会抛错
        async for _namespace, mode, chunk in graph.astream(  # 流式跑图, 每次拿一条 (来自哪层, 哪种模式, 内容)
            {"messages": history, "visited": []},  # 输入: 最近 20 条消息 + 本轮调度记录清零
            stream_mode=["messages", "updates", "custom"],  # 三种模式一起开: 正文 / 节点结果 / 主动推的事件
            subgraphs=True,  # 收专家小图里推的事件(不开这个, confirm 卡片传不出来)
        ):
            if mode == "messages":  # 模型吐字的流
                message_chunk, metadata = chunk  # 拆开: 这一小段文字 + 它出自哪个节点
                if metadata.get("langgraph_node") != "respond":  # 只要汇总节点的字: 专家干活时的输出是素材, 不给用户看
                    continue  # 其余节点(总控选路、专家子图)的字一律丢掉
                piece = message_chunk.text  # 这一小段文字(工具调用的空片段取出来是空串)
                if piece:  # 有真字才推, 空片段推了前端也只是多一次无意义刷新
                    answer_parts.append(piece)  # 攒起来, 结束后整段存库
                    yield {"type": "token", "content": piece}  # 事件: 正文的一个片段(前端做打字机效果)

            elif mode == "custom":  # 节点/工具主动推的事件: route 选路、confirm 确认卡片
                if not isinstance(chunk, dict):  # 不是字典就不认识, 跳过
                    continue
                if chunk.get("type") not in ("route", "confirm"):  # 只转这两种, 不认识的一律不往前端塞
                    continue
                if chunk["type"] == "route":  # 选路事件: 前端时间线要画"派了哪位专家、为什么"
                    trace_events.append(chunk)  # 记进轨迹, 刷新后还能重画时间线
                yield chunk  # 原样转给前端(confirm 不进轨迹: 卡片刷新后由待确认动作表还原)

            elif mode == "updates":  # 节点干完写回留言板的内容: 工具调用和工具返回都在这里
                if not isinstance(chunk, dict):  # 不是字典就不认识, 跳过
                    continue
                for node_name, update in chunk.items():  # 一个节点一项: 节点名 -> 它写回的内容
                    if not isinstance(update, dict):  # 写回的不是字典(比如总控直接返回下一站命令), 跳过
                        continue
                    if node_name == "respond":  # 汇总节点: 顺手记下它写回的完整答复, 万一一个 token 都没收到就用它
                        for item in update.get("messages") or []:  # 汇总只写回一条消息, 按列表遍历更稳妥
                            if isinstance(item, AIMessage) and item.text.strip():  # 有正文的 AI 消息就是这一轮的最终答复
                                final_answer = item.text.strip()  # 记下来当兜底正文
                    for item in update.get("messages") or []:  # 逐个看这个节点写回的消息(没写东西就是空)
                        if isinstance(item, AIMessage):  # 模型说"我要调工具"的那条消息
                            for call in item.tool_calls or []:  # 一条消息可能一次调好几个工具
                                # 去重键: 优先用模型给的调用ID, 个别模型不给ID就用"名字+序号"凑一个
                                call_id = call.get("id") or f"{call.get('name')}-{len(started_calls)}"
                                if call_id in started_calls:  # 已经报过开始(父图把子图的整段消息又报了一遍)
                                    continue  # 跳过, 时间线上不重复显示
                                started_calls.add(call_id)  # 记一笔, 下次再遇到直接跳过
                                name = call.get("name") or ""  # 工具英文名
                                event = {  # 事件: 开始调某个工具
                                    "type": "tool_start",  # 类型: 工具开始
                                    "name": name,  # 英文名(前端要自己配色也行)
                                    "label": TOOL_LABELS.get(name, name),  # 中文短名, 时间线上直接显示
                                    "args": call.get("args") or {},  # 传给工具的参数, 前端可以展开看
                                }
                                trace_events.append(event)  # 记进轨迹
                                yield event  # 转给前端
                        elif isinstance(item, ToolMessage):  # 工具跑完返回的那条消息
                            # 用工具调用ID和"开始"配对; 没有ID时同样凑一个
                            call_id = item.tool_call_id or f"{item.name}-{len(ended_calls)}"
                            if call_id in ended_calls:  # 已经报过结束(父图重复上报)
                                continue  # 跳过
                            ended_calls.add(call_id)  # 记一笔
                            summary = " ".join(item.text.split())  # 结果压成一行: 多行 JSON 在时间线上会把卡片撑得很高
                            if len(summary) > 160:  # 太长就截断: 时间线只放一句摘要, 详细内容用户点开原文看
                                summary = summary[:160] + "…"
                            event = {  # 事件: 工具跑完
                                "type": "tool_end",  # 类型: 工具结束
                                "name": item.name or "",  # 工具英文名
                                "ok": item.status != "error",  # 工具抛异常时状态是 error, 前端据此标红
                                "summary": summary,  # 一句话结果(原始 JSON 或中文报错)
                            }
                            trace_events.append(event)  # 记进轨迹
                            yield event  # 转给前端
    except ApiError as exc:  # 业务异常(工具调用参数不对/后端明确拒绝): 消息本身就是给用户看的中文, 原样发
        yield {"type": "error", "msg": exc.msg}  # 事件: 出错, 直接显示这句中文
        yield {"type": "done"}  # 补一个结束事件, 前端才会解锁输入框
        return  # 出错这一轮不写助手消息

    except Exception as exc:  # 模型超时、没配 key、限流之类: 按类型翻成中文提示, 别把英文原文甩给用户
        reason = str(exc) or "未知原因"  # 异常信息为空时给个说法, 免得前端看到"出错: "
        name = type(exc).__name__  # 异常类名: 判断超时/连不上/密钥错误靠它最省事
        if "Timeout" in name or "timed out" in reason.lower():  # 请求发出去了但等太久
            msg = "模型响应超时, 请稍后重试; 问题太长可以先拆小一点"
        elif "Connection" in name:  # 连不上模型服务(地址写错/没网)
            msg = "连不上模型服务, 请检查网络和 fastapi/.env 的 LLM_API_BASE"
        elif "Authentication" in name or "invalid_api_key" in reason:  # 密钥不对或已过期
            msg = "模型密钥无效或已过期, 请检查 fastapi/.env 的 LLM_API_KEY"
        elif "RateLimit" in name:  # 调用太频繁被限流
            msg = "模型调用太频繁, 请稍后再试"
        else:  # 其余情况保留原始报错, 但截断, 方便排查又不会刷屏
            msg = f"AI 助手出错: {reason[:300]}"  # 只留前 300 字
        yield {"type": "error", "msg": msg}  # 事件: 出错(中文原因带给用户)
        yield {"type": "done"}  # 补一个结束事件, 前端才会解锁输入框
        return  # 出错这一轮不写助手消息

    # 最终正文: 优先用流式拼出来的那一段(和用户在页面上看到的一模一样)
    content = "".join(answer_parts).strip() or final_answer or "（这一轮没有生成答复, 请换个问法再试）"
    append_message(session_id, user_id, "assistant", content, {"events": trace_events})  # 存助手消息 + 轨迹, 刷新后能重新渲染
    yield {"type": "done"}  # 事件: 本轮结束


async def confirm_action(
    action_id: int,  # 卡片ID(ai_pending_action 的主键)
    approved: bool,  # True 确认执行 / False 取消
    note: str | None,  # 用户顺手写的备注, 可以不填
    user_id: int,  # 当前用户ID: 只能处理自己的卡片
    token: str,  # 当前用户 token: 执行时原样透传给 SpringBoot
) -> dict:
    """处理一张确认卡片: 取消只改卡片状态, 确认才真正去调 SpringBoot; 无论哪种都写一条助手消息"""
    action = get_pending_action(action_id, user_id)  # 按卡片ID + 归属人查这一条, 别人的查不出来
    if action is None or action.get("status") != 0:  # 查不到, 或者已经处理过(重复点击第二次就是走到这)
        raise ApiError("该操作已处理或不存在, 请刷新会话后再试")  # 前端会把这句话弹给用户看
    session_id = action.get("sessionId") or ""  # 卡片挂在哪个会话下: 助手消息要写回同一个会话
    title = action.get("title") or "该操作"  # 卡片标题: 消息里要说清处理的是哪件事
    remark = f"。备注: {note.strip()}" if note and note.strip() else ""  # 用户写了备注就附在消息末尾

    if not approved:  # 用户点了取消: 业务数据一分不动
        mark_action(action_id, 2, note)  # 卡片改成已取消, 备注存进结果摘要, 以后复盘还看得到
        content = f"已取消「{title}」, 业务数据没有任何变化{remark}"  # 一句话告诉用户结果
        return {  # 返回给确认接口: 新写的助手消息 + 处理结果
            "message": append_message(session_id, user_id, "assistant", content),  # 消息存库, 前端直接追加到对话里
            "status": 2,  # 2 = 已取消
        }

    try:  # 用户点了确认: 真正去调 SpringBoot 的写接口
        # 按动作编号执行(6 选 1), 成功返回一句带单号的中文
        result = await execute_action(action.get("actionCode") or "", action.get("params") or {}, token)
    except ApiError as exc:  # 业务失败(比如状态刚被人改过): 后端的中文原因原样记下来
        mark_action(action_id, 3, exc.msg)  # 卡片改成执行失败, 原因存进结果摘要
        content = f"「{title}」执行失败: {exc.msg}{remark}"  # 助手消息里说清为什么没成功
        status = 3  # 3 = 执行失败
    except Exception as exc:  # 其它意外(网络断开之类): 也别让卡片一直挂在待确认里
        reason = str(exc) or "未知原因"  # 异常信息为空时给个说法
        mark_action(action_id, 3, reason)  # 卡片改成执行失败
        content = f"「{title}」执行失败: {reason}{remark}"  # 助手消息
        status = 3  # 3 = 执行失败
    else:  # 执行成功
        mark_action(action_id, 1, result)  # 卡片改成已执行, 结果(带单号)存起来
        content = f"「{title}」执行成功: {result}{remark}"  # 助手消息: 把单号和后续状态说清楚
        status = 1  # 1 = 已执行

    return {  # 返回给确认接口
        "message": append_message(session_id, user_id, "assistant", content),  # 无论成败都写一条助手消息
        "status": status,  # 1 已执行 / 3 执行失败
    }


def list_sessions(user_id: int) -> list[dict]:
    """当前用户的会话列表(最近活跃的在最上面), 直接转调存储层"""
    return fetch_sessions(user_id)  # 时间已转成字符串, 前端拿去直接渲染左侧列表


def list_messages(session_id: str, user_id: int) -> dict:
    """某个会话的全部消息 + 还没处理的确认卡片(刷新页面后重新画卡片用)"""
    return {
        "messages": fetch_messages(session_id, user_id),  # 按时间正序的消息列表(含 trace 轨迹)
        "pendingActions": list_pending_actions(session_id, user_id),  # 还没点过确认/取消的卡片
    }


def remove_session(session_id: str, user_id: int) -> int:
    """删掉整个会话(消息、卡片、会话本体一起删), 删不到说明不是他的或早就删了"""
    rows = delete_session(session_id, user_id)  # 三张表里属于这个会话的数据一并删除, 返回会话本体删了几行
    if rows == 0:  # 一行都没删到: 会话不存在, 或者不是这个用户的
        raise ApiError("会话不存在或已被删除")
    return rows  # 路由层据此返回成功
