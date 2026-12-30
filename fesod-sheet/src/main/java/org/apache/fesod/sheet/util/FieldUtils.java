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

package org.apache.fesod.sheet.util;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.fesod.common.util.MemberUtils;
import org.apache.fesod.common.util.StringUtils;
import org.apache.fesod.shaded.cglib.beans.BeanMap;
import org.apache.fesod.sheet.metadata.NullObject;

@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class FieldUtils {

    public static Class<?> nullObjectClass = NullObject.class;

    private static final int START_RESOLVE_FIELD_LENGTH = 2;

    /**
     * System property that, set to {@code false}, disables the fallback on Burningwave Reflection of
     * {@link #getField(Class, String, boolean)}: then the original exception is thrown when a field cannot be made
     * accessible.
     */
    public static final String REFLECTION_FALLBACK_PROPERTY = "fesod.reflection.fallback";

    private static final String REFLECTION_FALLBACK_FAQ =
            "https://fesod.apache.org/docs/sheet/help/faq/#inaccessibleobjectexception-on-the-module-path";

    private static final Set<String> REFLECTION_FALLBACK_WARNINGS = ConcurrentHashMap.newKeySet();

    public static Class<?> getFieldClass(Map dataMap, String fieldName, Object value) {
        if (dataMap instanceof BeanMap) {
            Class<?> fieldClass = ((BeanMap) dataMap).getPropertyType(fieldName);
            if (fieldClass != null) {
                return fieldClass;
            }
        }
        return getFieldClass(value);
    }

    public static Class<?> getFieldClass(Object value) {
        if (value != null) {
            return value.getClass();
        }
        return nullObjectClass;
    }

    /**
     * Parsing the name matching cglib。
     * <pre>
     *     null -&gt; null
     *     string1 -&gt; string1
     *     String2 -&gt; string2
     *     sTring3 -&gt; STring3
     *     STring4 -&gt; STring4
     *     STRING5 -&gt; STRING5
     *     STRing6 -&gt; STRing6
     * </pre>
     *
     * @param field field
     * @return field name.
     */
    public static String resolveCglibFieldName(Field field) {
        if (field == null) {
            return null;
        }
        String fieldName = field.getName();
        if (StringUtils.isBlank(fieldName) || fieldName.length() < START_RESOLVE_FIELD_LENGTH) {
            return fieldName;
        }
        char firstChar = fieldName.charAt(0);
        char secondChar = fieldName.charAt(1);
        if (Character.isUpperCase(firstChar) == Character.isUpperCase(secondChar)) {
            return fieldName;
        }
        if (Character.isUpperCase(firstChar)) {
            return buildFieldName(Character.toLowerCase(firstChar), fieldName);
        }
        return buildFieldName(Character.toUpperCase(firstChar), fieldName);
    }

    private static String buildFieldName(char firstChar, String fieldName) {
        return firstChar + fieldName.substring(1);
    }

    /**
     * Gets an accessible {@link Field} by name respecting scope. Superclasses/interfaces will be considered.
     *
     * @param cls       the {@link Class} to reflect, must not be {@code null}
     * @param fieldName the field name to obtain
     * @return the Field object
     * @throws IllegalArgumentException if the class is {@code null}, or the field name is blank or empty
     */
    public static Field getField(final Class<?> cls, final String fieldName) {
        final Field field = getField(cls, fieldName, false);
        MemberUtils.setAccessibleWorkaround(field);
        return field;
    }

    /**
     * Gets an accessible {@link Field} by name, breaking scope if requested. Superclasses/interfaces will be
     * considered.
     *
     * @param cls         the {@link Class} to reflect, must not be {@code null}
     * @param fieldName   the field name to obtain
     * @param forceAccess whether to break scope restrictions using the
     *                    {@link java.lang.reflect.AccessibleObject#setAccessible(boolean)} method. {@code false} will
     *                    only
     *                    match {@code public} fields.
     * @return the Field object
     * @throws NullPointerException if the class is {@code null}
     * @throws IllegalArgumentException if the field name is blank or empty or is matched at multiple places
     * in the inheritance hierarchy
     */
    public static Field getField(final Class<?> cls, final String fieldName, final boolean forceAccess) {
        Validate.isTrue(cls != null, "The class must not be null");
        Validate.isTrue(StringUtils.isNotBlank(fieldName), "The field name must not be blank/empty");
        // FIXME is this workaround still needed? lang requires Java 6
        // Sun Java 1.3 has a bugged implementation of getField hence we write the
        // code ourselves

        // getField() will return the Field object with the declaring class
        // set correctly to the class that declares the field. Thus requesting the
        // field on a subclass will return the field from the superclass.
        //
        // priority order for lookup:
        // searchclass private/protected/package/public
        // superclass protected/package/public
        // private/different package blocks access to further superclasses
        // implementedinterface public

        // check up the superclass hierarchy
        for (Class<?> acls = cls; acls != null; acls = acls.getSuperclass()) {
            try {
                final Field field = acls.getDeclaredField(fieldName);
                // getDeclaredField checks for non-public scopes as well
                // and it returns accurate results
                if (!Modifier.isPublic(field.getModifiers())) {
                    if (forceAccess) {
                        setAccessible(field);
                    } else {
                        continue;
                    }
                }
                return field;
            } catch (final NoSuchFieldException ex) { // NOPMD
                // ignore
            }
        }
        // check the public interface case. This must be manually searched for
        // incase there is a public supersuperclass field hidden by a private/package
        // superclass field.
        Field match = null;
        for (final Class<?> class1 : ClassUtils.getAllInterfaces(cls)) {
            try {
                final Field test = class1.getField(fieldName);
                Validate.isTrue(
                        match == null,
                        "Reference to field %s is ambiguous relative to %s"
                                + "; a matching field exists on two or more implemented interfaces.",
                        fieldName,
                        cls);
                match = test;
            } catch (final NoSuchFieldException ex) { // NOPMD
                // ignore
            }
        }
        return match;
    }

    /**
     * Resolves and retrieves all declared fields from the specified class and its inheritance hierarchy.
     * If a field with the same name (resolved by CGLIB) is declared in both a subclass and a superclass,
     * the subclass field definition takes precedence.
     *
     * @param cls the target {@link Class}, must not be {@code null}
     * @return a {@link List} containing all resolved fields, or an empty list if no fields are found
     */
    public static List<Field> resolveAllFields(Class<?> cls) {
        Validate.isTrue(cls != null, "The class must not be null");

        List<Field> result = new ArrayList<>();
        Set<String> fieldNames = new HashSet<>();
        Class<?> tempClass = cls;
        while (tempClass != null && tempClass != Object.class) {
            for (Field field : tempClass.getDeclaredFields()) {
                boolean shouldSkip = Modifier.isStatic(field.getModifiers())
                        || field.isSynthetic()
                        || !fieldNames.add(resolveCglibFieldName(field));
                if (shouldSkip) {
                    continue;
                }
                result.add(field);
            }
            tempClass = tempClass.getSuperclass();
        }
        return result;
    }

    /**
     * Makes a field accessible. When {@code setAccessible} fails, as for the fields of the packages that a module
     * does not open to Fesod, this tries Burningwave Reflection ({@code org.burningwave:reflection}) if it is in the
     * class path together with ToolFactory JVM Driver ({@code io.github.toolfactory:jvm-driver}), unless the system
     * property {@value #REFLECTION_FALLBACK_PROPERTY} is {@code false}. Both are accessed through reflection, so
     * Fesod does not depend on them. The first time a field is made accessible this way, a warning names it.
     *
     * @param field the field to make accessible
     */
    private static void setAccessible(final Field field) {
        try {
            field.setAccessible(true);
        } catch (RuntimeException e) {
            if (!isReflectionFallbackEnabled() || !BurningwaveReflection.setAccessible(field)) {
                throw e;
            }
            String fieldName = field.getDeclaringClass().getName() + "." + field.getName();
            if (REFLECTION_FALLBACK_WARNINGS.add(fieldName)) {
                log.warn(
                        "{} is not accessible to Fesod ({}), so it was made accessible through Burningwave Reflection. "
                                + "To open its package explicitly instead, start the JVM with --add-opens, see {}. "
                                + "To disable this fallback, set -D{}=false.",
                        fieldName,
                        e.getMessage(),
                        REFLECTION_FALLBACK_FAQ,
                        REFLECTION_FALLBACK_PROPERTY);
            }
        }
    }

    private static boolean isReflectionFallbackEnabled() {
        return !"false"
                .equalsIgnoreCase(
                        System.getProperty(REFLECTION_FALLBACK_PROPERTY, "true").trim());
    }

    private static final class BurningwaveReflection {
        private static final Object FACADE;
        private static final Method SET_ACCESSIBLE;

        static {
            Object facade = null;
            Method setAccessible = null;
            try {
                Class<?> facadeClass =
                        Class.forName("org.burningwave.reflection.Facade", true, FieldUtils.class.getClassLoader());
                Object instance = facadeClass.getField("INSTANCE").get(null);
                // the driver is null when ToolFactory JVM Driver is not available
                if (facadeClass.getMethod("getDriver").invoke(instance) != null) {
                    setAccessible = facadeClass.getMethod("setAccessible", AccessibleObject.class, boolean.class);
                    facade = instance;
                }
            } catch (Throwable t) {
                // Burningwave Reflection is not available
            }
            FACADE = facade;
            SET_ACCESSIBLE = setAccessible;
        }

        private BurningwaveReflection() {}

        static boolean setAccessible(final AccessibleObject member) {
            if (FACADE == null) {
                return false;
            }
            try {
                SET_ACCESSIBLE.invoke(FACADE, member, Boolean.TRUE);
                return true;
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
