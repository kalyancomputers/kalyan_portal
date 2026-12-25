package com.kalyancomputers.portal.common.logging;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.IThrowableProxy;

/** Prefixes every stack trace line, so text in an exception message cannot pass for a new log entry. */
public class SafeThrowableConverter extends ThrowableProxyConverter {

    @Override
    protected String throwableProxyToString(IThrowableProxy throwable) {
        StringBuilder safe = new StringBuilder();
        LogText.maskSecrets(super.throwableProxyToString(throwable)).lines()
                .forEach(line -> safe.append("    | ").append(LogText.clean(line)).append(System.lineSeparator()));
        return safe.toString();
    }
}
