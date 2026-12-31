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

import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.Validate;

/**
 * A {@link MessageSource} implementation backed by a resource bundle.
 */
public class ResourceBundleMessageSource extends AbstractMessageSource {

    /**
     * The default base name.
     */
    private static final String DEFAULT_BASE_NAME = "messages";

    /**
     * The base name of the resource bundle.
     */
    private final String baseName;

    /**
     * The control which gives information for the resource bundle loading process.
     */
    private final ResourceBundle.Control control;

    /**
     * The class loader used to load resource bundles.
     */
    private final ClassLoader classLoader;

    /**
     * Cache to hold loaded ResourceBundles.
     */
    private final Map<Locale, ResourceBundleHolder> cachedBundles = new ConcurrentHashMap<>();

    public ResourceBundleMessageSource() {
        this(DEFAULT_BASE_NAME);
    }

    public ResourceBundleMessageSource(String baseName) {
        this(baseName, false);
    }

    public ResourceBundleMessageSource(String baseName, boolean useCodeAsDefault) {
        this(baseName, useCodeAsDefault, null, null);
    }

    public ResourceBundleMessageSource(String baseName, ResourceBundle.Control control) {
        this(baseName, false, null, control);
    }

    public ResourceBundleMessageSource(
            String baseName, boolean useCodeAsDefault, ClassLoader classLoader, ResourceBundle.Control control) {
        Validate.notBlank(baseName, "Base name must not be empty");

        this.baseName = baseName;
        this.classLoader = classLoader == null ? getDefaultClassLoader() : classLoader;
        this.control = control;
        setUseCodeAsDefaultMessage(useCodeAsDefault);
    }

    @Override
    protected String doResolveCode(String code, Locale locale) {
        ResourceBundle bundle = getResourceBundle(locale);
        if (bundle == null || !bundle.containsKey(code)) {
            return null;
        }

        try {
            return bundle.getString(code);
        } catch (MissingResourceException ex) {
            return null;
        }
    }

    /**
     * Returns a ResourceBundle for the given locale and baseName.
     */
    private ResourceBundle getResourceBundle(Locale locale) {
        if (hasTtlPolicy(locale)) {
            try {
                return doGetBundle(locale);
            } catch (MissingResourceException ex) {
                return null;
            }
        }
        ResourceBundleHolder holder = this.cachedBundles.get(locale);
        if (holder != null) {
            return holder.bundle;
        }
        try {
            holder = new ResourceBundleHolder(doGetBundle(locale));
        } catch (MissingResourceException ex) {
            holder = ResourceBundleHolder.NONE;
        }

        this.cachedBundles.put(locale, holder);
        return holder.bundle;
    }

    private ResourceBundle doGetBundle(Locale locale) throws MissingResourceException {
        if (control == null) {
            return ResourceBundle.getBundle(baseName, locale, classLoader);
        }
        return ResourceBundle.getBundle(baseName, locale, classLoader, control);
    }

    private static ClassLoader getDefaultClassLoader() {
        ClassLoader result = Thread.currentThread().getContextClassLoader();
        if (result == null) {
            return ResourceBundleMessageSource.class.getClassLoader();
        }
        return result;
    }

    private boolean hasTtlPolicy(Locale locale) {
        return control != null
                && control.getTimeToLive(baseName, locale) != ResourceBundle.Control.TTL_NO_EXPIRATION_CONTROL;
    }

    @RequiredArgsConstructor
    private static class ResourceBundleHolder {
        static final ResourceBundleHolder NONE = new ResourceBundleHolder(null);

        final ResourceBundle bundle;
    }
}
