/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.fesod.sheet.i18n;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;
import org.apache.fesod.sheet.exception.NoSuchMessageException;

/**
 * Abstract implementation of the {@link MessageSource} interface,
 * providing common functionality for message resolution, lookup, and interpolation.
 */
public abstract class AbstractMessageSource implements MessageSource {

    private static final char PREFIX = '{';
    private static final char SUFFIX = '}';
    private static final char ESCAPE = '\\';

    /**
     * whether to use the message code as default message.
     */
    @Getter
    @Setter
    private boolean useCodeAsDefaultMessage = false;

    /**
     * Resolve a message for the given code and locale.
     *
     * @param code the message code
     * @param locale the target locale to use
     * @return the resolved message
     * @throws NoSuchMessageException if the message is not found
     */
    @Override
    public String getMessage(String code, Locale locale) throws NoSuchMessageException {
        String msg = getMessageInternal(code, locale, new LinkedHashSet<>(4));
        if (msg != null) {
            return msg;
        }
        throw new NoSuchMessageException(code, locale);
    }

    /**
     * Interpolate the given message template.
     *
     * @param messageTemplate the message template
     * @param locale the target locale to use
     * @return the interpolated message
     */
    @Override
    public String interpolate(String messageTemplate, Locale locale) {
        if (StringUtils.isEmpty(messageTemplate)) {
            return messageTemplate;
        }
        return replaceParameters(messageTemplate, locale, new LinkedHashSet<>(4));
    }

    /**
     * Resolve the raw message template for the given code.
     *
     * @param code the message code
     * @param locale the locale to use
     * @return the raw message
     */
    protected abstract String doResolveCode(String code, Locale locale);

    private String getRawMessage(String code, Locale locale) {
        if (code == null) {
            return null;
        }
        return doResolveCode(code, locale == null ? Locale.getDefault() : locale);
    }

    private String getMessageInternal(String code, Locale locale, Set<String> visitedParameters) {
        String msg = getRawMessage(code, locale);
        if (msg != null) {
            return replaceParameters(msg, locale, visitedParameters);
        }
        return isUseCodeAsDefaultMessage() ? code : null;
    }

    private String replaceParameters(String message, Locale locale, Set<String> visitedParameters) {
        if (StringUtils.isEmpty(message) || (message.indexOf(PREFIX) == -1 && message.indexOf(ESCAPE) == -1)) {
            return message;
        }

        int length = message.length();
        StringBuilder builder = new StringBuilder(length);
        int startIndex = -1;

        for (int i = 0; i < length; i++) {
            char c = message.charAt(i);

            // Handle redundant escape characters
            if (c == ESCAPE) {
                if (startIndex != -1) {
                    throw new IllegalArgumentException(String.format(
                            "The message template '%s' contains illegal escape character inside parameter", message));
                }
                if (i + 1 < length) {
                    char next = message.charAt(i + 1);
                    if (next == PREFIX || next == SUFFIX || next == ESCAPE) {
                        builder.append(next);
                        i++;
                        continue;
                    }
                }
            }
            if (c == PREFIX) {
                if (startIndex != -1) {
                    throw new IllegalArgumentException(
                            String.format("The message template '%s' contains nested parameters", message));
                }
                startIndex = i;
            } else if (c == SUFFIX && startIndex != -1) {
                builder.append(resolveParameter(message.substring(startIndex + 1, i), locale, visitedParameters));
                startIndex = -1;
            } else if (startIndex == -1) {
                builder.append(c);
            }
        }

        if (startIndex != -1) {
            throw new IllegalArgumentException(
                    String.format("The message template '%s' contains unclosed parameter", message));
        }
        return builder.toString();
    }

    private String resolveParameter(String parameter, Locale locale, Set<String> visitedParameters) {
        if (!visitedParameters.add(parameter)) {
            throw new IllegalArgumentException("Circular reference detected: '{"
                    + String.join(" -> ", visitedParameters) + " -> " + parameter + "}'");
        }

        try {
            String value = getMessageInternal(parameter, locale, visitedParameters);
            return value != null ? value : PREFIX + parameter + SUFFIX;
        } finally {
            visitedParameters.remove(parameter);
        }
    }
}
