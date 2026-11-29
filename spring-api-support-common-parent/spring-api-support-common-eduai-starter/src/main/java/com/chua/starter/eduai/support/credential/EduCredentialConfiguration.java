package com.chua.starter.eduai.support.credential;

import com.chua.starter.eduai.dimension.mapper.EduStudentMapper;
import com.chua.starter.eduai.dimension.mapper.EduTeacherMapper;
import com.chua.starter.oauth.client.support.credential.CredentialProvider;
import com.chua.starter.oauth.client.support.credential.CredentialResolver;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 注册教育域凭据，登录响应与日志由系统登录入口处理。
 *
 * <p>由解析器持有 Spring 创建的实例，并在上下文关闭时解除绑定。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Slf4j
@Configuration
public class EduCredentialConfiguration {

    private CredentialProvider studentProvider;
    private CredentialProvider teacherProvider;

    /**
     * @param studentMapper 学生档案查询
     * @return 学生凭据实现
     */
    @Bean
    public CredentialProvider studentCredentialProvider(EduStudentMapper studentMapper) {
        var provider = new StudentCredentialProvider(studentMapper);
        studentProvider = provider;
        CredentialResolver.bind("student", provider);
        log.info("[EduCredential] 已注册学生凭据校验实现 - 注册名: student");
        return provider;
    }

    /**
     * @param teacherMapper 教师档案查询
     * @return 教师凭据实现
     */
    @Bean
    public CredentialProvider teacherCredentialProvider(EduTeacherMapper teacherMapper) {
        var provider = new TeacherCredentialProvider(teacherMapper);
        teacherProvider = provider;
        CredentialResolver.bind("teacher", provider);
        log.info("[EduCredential] 已注册教师凭据校验实现 - 注册名: teacher");
        return provider;
    }

    /**
     * 释放当前上下文创建的凭据实例。
     */
    @PreDestroy
    public void releaseCredentialProviders() {
        CredentialResolver.unbind("student", studentProvider);
        CredentialResolver.unbind("teacher", teacherProvider);
    }
}
