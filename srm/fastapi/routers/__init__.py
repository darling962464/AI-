"""
路由聚合注册

新增业务模块(如 student)时: 在 routers/ 下新建模块文件, 然后只在下方 ALL_ROUTERS
列表中追加一行 import 与一项注册即可, main.py 无需改动。
"""
from routers import ai, index, java  # 项目内: 各模块路由

# 全部模块路由器(按注册顺序排列; 新增模块在此追加)
ALL_ROUTERS = [
    index.router,  # 首页(公开)
    java.router,  # SpringBoot服务调用(公开探活)
    ai.router,  # AI智能助手(全部接口需登录)
]
