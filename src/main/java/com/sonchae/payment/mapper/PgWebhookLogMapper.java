package com.sonchae.payment.mapper;

import com.sonchae.payment.constants.WebhookResult;
import com.sonchae.payment.domain.PgWebhookLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PgWebhookLogMapper {

    /** 수신 기록. 생성된 id 는 log.id 에 채워진다. */
    int insert(PgWebhookLog log);

    int updateResult(@Param("id") Long id, @Param("result") WebhookResult result);
}
