package com.deveyk.orderflow.shared.redis.exception;

import com.deveyk.orderflow.shared.domain.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

// RDS öneki (06 §3.3).
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum RedisErrorCode implements ErrorCode {

    REDIS_UNAVAILABLE(
            "RDS_001",
            "REDIS_UNAVAILABLE",
            "Redis is unavailable for {0}"
    );

    private final String code;
    private final String header;
    private final String defaultMessage;
}
