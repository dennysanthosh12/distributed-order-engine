package com.orderengine.contracts.error;

import java.net.URI;
import java.time.Instant;

public record ApiErrorResponse(
        URI type,
        String title,
        int status,
        String detail,
        String instance,
        String traceId,
        Instant timestamp
) {}