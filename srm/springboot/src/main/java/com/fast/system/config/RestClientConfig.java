package com.fast.system.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Python(FastAPI) 服务调用配置类
 *
 * 本项目的架构是"双后端":
 * 1. SpringBoot(8080端口): 主后端, 负责认证、业务逻辑、数据库操作
 * 2. FastAPI(8000端口): Python后端, 负责AI、数据分析等Python生态擅长的事情
 *
 * 这个类负责创建一个专门调用 FastAPI 服务的 HTTP 客户端(RestClient),
 * 可以把它理解为 SpringBoot 和 Python 之间的"专线电话"
 * 服务地址读取自 application.yml 中的 python.api 配置项(见 PythonConfig)
 */
@Configuration //告诉spring: 这是一个配置类, 启动时要加载我
public class RestClientConfig {

    /**
     * 创建调用 Python 服务的 RestClient
     *
     * RestClient 是 Spring 6.1 / SpringBoot 3.2+ 提供的同步HTTP客户端,
     * 用法类似老牌的 RestTemplate, 但采用链式调用API, 是官方推荐的替代方案
     * 由于本项目已引入 spring-boot-starter-web, 无需额外添加任何依赖
     *
     * @return 配置好的 RestClient 实例(注册到spring容器, 全局复用)
     */
    @Bean //告诉spring: 这个方法返回的对象要放到容器里进行管理
    public RestClient pythonRestClient() {
        //请求工厂: 底层真正负责发起网络连接的组件
        //作用是给请求加上超时控制, 防止对方服务卡死时把我们的请求线程一直挂起
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        //连接超时3秒: FastAPI 服务没启动时快速失败, 直接把错误返回给调用方
        factory.setConnectTimeout(3000);
        //读取超时10秒: Python 侧的AI分析、OCR等任务可能较慢, 这里留足余量
        factory.setReadTimeout(10000);

        return RestClient.builder()
                //服务地址从 application.yml 的 python.api 读取(换环境/换端口只改配置)
                //之后调用时只需要写相对路径(如 "/"), 会自动拼接
                .baseUrl(PythonConfig.getApi())
                .requestFactory(factory)
                .build();
    }
}
