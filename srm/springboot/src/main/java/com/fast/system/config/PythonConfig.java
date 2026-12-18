package com.fast.system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 读取 Python(FastAPI) 服务相关配置
 *
 * 这个类与 fastConfig 是同一套路, 负责读取application.yml中
 * 以 python 开头的自定义配置项
 */
@Component //告诉spring: "我是一个组件, 请把我放到容器里管理"
@ConfigurationProperties(prefix = "python") //核心注解: 读取配置文件中以python开头的配置项
public class PythonConfig {

    /**
     * FastAPI 服务地址
     *
     * 这个变量对应配置文件中的: python.api
     * 使用static静态变量, 这样可以通过类名直接访问, 比如: PythonConfig.getApi()
     */
    private static String api;

    public static String getApi() {
        return api;
    }

    /**
     * 设置FastAPI服务地址
     *
     * spring会自动调用这个方法, 把配置文件中的值传进来
     * 过程:
     * 1. spring启动时, 读取配置文件
     * 2. 找到 python.api = http://localhost:8000
     * 3. 创建PythonConfig对象
     * 4. 调用setApi("http://localhost:8000")
     *
     * @param api 从配置文件中读取到的FastAPI服务地址
     */
    public void setApi(String api) {
        PythonConfig.api = api;
    }
}
