package com.fast.system.service;

import com.fast.system.domain.AjaxResult;

/**
 * Python(FastAPI) 服务调用 service
 */
public interface IPythonService {

    /**
     * 调用 FastAPI 的根路径接口(/), 验证 SpringBoot -> Python 链路是否打通
     *
     * @return Python 服务返回的探活信息
     */
    AjaxResult pingPython();
}
