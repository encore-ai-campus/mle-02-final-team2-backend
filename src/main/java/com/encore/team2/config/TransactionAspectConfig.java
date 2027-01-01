package com.encore.team2.config;

import java.util.Collections;

import org.springframework.aop.Advisor;
import org.springframework.aop.aspectj.AspectJExpressionPointcut;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionManager;
import org.springframework.transaction.interceptor.NameMatchTransactionAttributeSource;
import org.springframework.transaction.interceptor.RollbackRuleAttribute;
import org.springframework.transaction.interceptor.RuleBasedTransactionAttribute;
import org.springframework.transaction.interceptor.TransactionInterceptor;

/**
 * 서비스 메서드 이름 규칙에 따라 트랜잭션을 적용한다. DB 프로파일(db)에서만 동작한다.
 *
 * @since 2026. 12. 30
 */
@Configuration
@Profile("db")
public class TransactionAspectConfig {

    private final TransactionManager transactionManager;

    // 스프링 부트가 자동으로 주입해주는 트랜잭션 매니저
    public TransactionAspectConfig(TransactionManager transactionManager) {
        this.transactionManager = transactionManager;
    }

    /** 메서드 이름 접두어별 트랜잭션 속성 */
    @Bean
    public TransactionInterceptor txAdvice() {
        // 1. 쓰기 트랜잭션 설정 (CUD: 데이터 변경용)
        RuleBasedTransactionAttribute writeAttr = new RuleBasedTransactionAttribute();
        writeAttr.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        // 모든 예외(Exception) 발생 시 롤백 수행하도록 설정
        writeAttr.setRollbackRules(Collections.singletonList(new RollbackRuleAttribute(Exception.class)));

        // 2. 읽기 전용 트랜잭션 설정 (R: 조회용 성능 최적화)
        RuleBasedTransactionAttribute readAttr = new RuleBasedTransactionAttribute();
        readAttr.setReadOnly(true);

        // 3. 메서드 이름 패턴에 따른 트랜잭션 매칭 규칙 정의
        NameMatchTransactionAttributeSource txSource = new NameMatchTransactionAttributeSource();

        // [기본 쓰기 규칙]
        txSource.addTransactionalMethod("insert*", writeAttr);
        txSource.addTransactionalMethod("update*", writeAttr);
        txSource.addTransactionalMethod("delete*", writeAttr);
        txSource.addTransactionalMethod("modify*", writeAttr);

        // [추가 쓰기 규칙]
        txSource.addTransactionalMethod("upsert*", writeAttr);
        txSource.addTransactionalMethod("sync*", writeAttr);
        
        
        // [읽기 전용 규칙]
        txSource.addTransactionalMethod("select*", readAttr);
        txSource.addTransactionalMethod("get*", readAttr);
        txSource.addTransactionalMethod("find*", readAttr);
        txSource.addTransactionalMethod("search*", readAttr);

        return new TransactionInterceptor(transactionManager, txSource);
    }

    /** service 패키지의 *Service 에 트랜잭션을 건다. */
    @Bean
    public Advisor txAdviceAdvisor() {
        AspectJExpressionPointcut pointcut = new AspectJExpressionPointcut();
        
        // 대상: 하위 패키지를 포함한 service 패키지의 *Service 클래스
        pointcut.setExpression("execution(* com.encore.team2..service..*Service.*(..))");
        
        return new DefaultPointcutAdvisor(pointcut, txAdvice());
    }
}
