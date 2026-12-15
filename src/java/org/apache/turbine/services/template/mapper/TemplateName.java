package org.apache.turbine.services.template.mapper;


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


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

/**
 * Immutable, validated representation of a template name.
 *
 * <p>This is the only place in the template service which interprets the raw
 * template name coming from a request (or from a link). Everything downstream
 * works on the validated component list of this object, so the class lookup and the
 * template file lookup can no longer disagree.
 *
 * <p>The accepted grammar is
 *
 * <pre>
 * name        := component ( ',' component )*
 * component   := simple
 *              | simple '.' extension                    -- last component only
 * simple      := [A-Za-z0-9_-]+
 * extension   := [A-Za-z0-9]+
 * </pre>
 *
 * <p>A template name is a comma separated list of components and nothing else. The
 * name is never a path: the {@code '/'} of a file system path is not a separator and
 * not a legal character either.
 *
 * <p>This is not pedantry. The template name is handed to the template engine
 * prefixed with the module prefix ({@code screens/}, {@code layouts/}, ...), so a
 * {@code '/'} in the name produces a doubled separator ({@code screens//x.vm}) or a
 * relative path component ({@code screens/./x.vm}). A file system resource loader
 * hides that, because {@link java.io.File} normalises the path, but a resource loader
 * which reads the entries of a jar does not: Velocity's {@code JarResourceLoader} maps
 * a name to a zip entry verbatim and answers
 * {@code ResourceNotFoundException: Unable to find resource 'screens//x.vm'} for a
 * template which is perfectly present in the jar. Template names are looked up in jars
 * all the time, so a name with a {@code '/'} in it is rejected instead of being
 * silently repaired. Everything else is rejected as well, in particular
 * <ul>
 *   <li>empty components next to a {@code ','} ({@code ,}, {@code ,,}, {@code a,,b.vm},
 *       {@code existing,}) — the canonical form has to be well formed</li>
 *   <li>{@code .} and {@code ..} components and any component starting with {@code '.'}
 *       (path traversal, hidden file tricks)</li>
 *   <li>{@code '.'} anywhere but in the last component, and more than one {@code '.'}
 *       ({@code a.b.C.vm}, {@code a,.,b.vm})</li>
 *   <li>characters outside {@code [A-Za-z0-9_-]} in a component and
 *       {@code [A-Za-z0-9]} in the extension ({@code a b.vm}, {@code a\b.vm},
 *       {@code %2e}, control characters) — this covers every {@code '/'} spelling,
 *       {@code secure/Admin.vm}, {@code /secure/Admin.vm}, {@code ./secure,Admin.vm}
 *       and {@code secure//Admin.vm}</li>
 *   <li>names longer than {@value #MAX_LENGTH} characters and components longer than
 *       {@value #MAX_COMPONENT_LENGTH} characters</li>
 * </ul>
 *
 * <p>Rejection is not an error condition but user input: {@link #parse(String)}
 * returns an empty {@link Optional} and the mappers turn that into a {@code null}
 * mapping, which makes the request fail closed.
 *
 * <p>Instances are immutable and therefore thread safe.
 *
 * @author <a href="mailto:gk@apache.org">Georg Kallidis</a>
 * @version $Id$
 */
public final class TemplateName
{
    /** The separator used between the components of the canonical form. */
    public static final char COMPONENT_SEPARATOR = ',';

    /**
     * The path separator of the template engine path built by {@link #getTemplatePath()}.
     * It is the output of the mapping, not an accepted separator of a template name.
     */
    public static final char PATH_SEPARATOR = '/';

    /** The separator between a component and its extension. */
    public static final char EXTENSION_SEPARATOR = '.';

    /** Maximum length of a complete template name. */
    public static final int MAX_LENGTH = 255;

    /** Maximum length of a single component. */
    public static final int MAX_COMPONENT_LENGTH = 64;

    /** Maximum number of characters of a raw name that are echoed into a log message. */
    private static final int MAX_LOG_LENGTH = 64;

    /** The characters which are allowed in a component. */
    private static final Pattern COMPONENT_PATTERN = Pattern.compile("[A-Za-z0-9_-]+");

    /** The characters which are allowed in an extension. */
    private static final Pattern EXTENSION_PATTERN = Pattern.compile("[A-Za-z0-9]+");

    /** The components in request order, the last one may carry an extension. */
    private final List<String> components;

    /** The extension of the last component without the leading dot, may be null. */
    private final String extension;

    /**
     * Creates a new instance. Only called from {@link #parse(String)} after validation.
     *
     * @param components the validated components.
     * @param extension the extension of the last component, may be null.
     */
    private TemplateName(List<String> components, String extension)
    {
        this.components = Collections.unmodifiableList(components);
        this.extension = extension;
    }

    /**
     * Parses the given raw template name.
     *
     * @param raw the raw name as it came from the request or from a link.
     * @return the parsed name, or {@link Optional#empty()} if the raw value is not a legal name.
     */
    public static Optional<TemplateName> parse(String raw)
    {
        if (raw == null || raw.isEmpty() || raw.length() > MAX_LENGTH)
        {
            return Optional.empty();
        }

        // R1: no whitespace at all, saves the trimming and keeps the log clean.
        for (int i = 0; i < raw.length(); i++)
        {
            if (Character.isWhitespace(raw.charAt(i)))
            {
                return Optional.empty();
            }
        }

        List<String> components = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (int i = 0; i < raw.length(); i++)
        {
            char c = raw.charAt(i);

            if (c == COMPONENT_SEPARATOR)
            {
                if (current.length() == 0)
                {
                    // ",", ",,", "a,,b.vm" - the canonical form must be well formed.
                    return Optional.empty();
                }

                components.add(current.toString());
                current.setLength(0);
            }
            else
            {
                current.append(c);
            }
        }

        if (current.length() == 0)
        {
            // "existing," - trailing separator of the canonical form.
            return Optional.empty();
        }

        components.add(current.toString());

        int last = components.size() - 1;

        for (int i = 0; i <= last; i++)
        {
            if (!isValidComponent(components.get(i), i == last))
            {
                return Optional.empty();
            }
        }

        return Optional.of(new TemplateName(components, extensionOf(components.get(last))));
    }

    /**
     * Convenience method for the mappers, which work with {@code null} instead of
     * an {@link Optional}.
     *
     * @param raw the raw name as it came from the request or from a link.
     * @return the parsed name, or null if the raw value is not a legal name.
     */
    public static TemplateName parseOrNull(String raw)
    {
        return parse(raw).orElse(null);
    }

    /**
     * Validates a single component against R3 to R7.
     *
     * @param component the component to check, never empty.
     * @param last whether this is the last component, which may carry an extension.
     * @return true if the component is legal.
     */
    private static boolean isValidComponent(String component, boolean last)
    {
        if (component.length() > MAX_COMPONENT_LENGTH)
        {
            return false;
        }

        // R3/R5: ".", ".." and every component starting with a dot.
        if (component.charAt(0) == EXTENSION_SEPARATOR)
        {
            return false;
        }

        int dotIndex = component.indexOf(EXTENSION_SEPARATOR);

        if (dotIndex < 0)
        {
            return COMPONENT_PATTERN.matcher(component).matches();
        }

        // R4: a dot is only legal once and only in the last component.
        if (!last || dotIndex != component.lastIndexOf(EXTENSION_SEPARATOR))
        {
            return false;
        }

        String simple = component.substring(0, dotIndex);
        String extension = component.substring(dotIndex + 1);

        return COMPONENT_PATTERN.matcher(simple).matches()
            && EXTENSION_PATTERN.matcher(extension).matches();
    }

    /**
     * Returns the extension of a validated component.
     *
     * @param component the validated component, may carry an extension.
     * @return the extension without the dot, or null if the component has none.
     */
    private static String extensionOf(String component)
    {
        int dotIndex = component.lastIndexOf(EXTENSION_SEPARATOR);

        return (dotIndex < 0) ? null : component.substring(dotIndex + 1);
    }

    /**
     * Shortens and cleans a raw name so it can be written to a log message without
     * echoing control characters back to the caller.
     *
     * <p>Used by the mappers and by the optional {@code ValidateTemplateValve} to log a
     * rejected name safely. This is a utility method and not part of the template name
     * contract.
     *
     * @param raw the raw name, may be null.
     * @return a printable, truncated version of the name.
     */
    public static String sanitiseForLog(String raw)
    {
        if (raw == null)
        {
            return "null";
        }

        String truncated = StringUtils.abbreviate(raw, MAX_LOG_LENGTH);
        StringBuilder sb = new StringBuilder(truncated.length());

        for (int i = 0; i < truncated.length(); i++)
        {
            char c = truncated.charAt(i);
            sb.append(Character.isISOControl(c) ? '?' : c);
        }

        return sb.toString();
    }

    /**
     * @return the components in request order, e.g. {@code [secure, Admin.vm]}; never empty.
     */
    public List<String> getComponents()
    {
        return components;
    }

    /**
     * @return the extension without the dot, e.g. {@code vm}; null if absent.
     */
    public String getExtension()
    {
        return extension;
    }

    /**
     * @return the class/module name, {@code secure.Admin} (extension stripped).
     */
    public String getClassName()
    {
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < components.size(); i++)
        {
            if (i > 0)
            {
                sb.append(EXTENSION_SEPARATOR);
            }
            sb.append(StringUtils.substringBeforeLast(components.get(i), String.valueOf(EXTENSION_SEPARATOR)));
        }

        return sb.toString();
    }

    /**
     * @return the engine relative path, {@code secure/Admin.vm} (extension kept); this is
     *         what the template engine is asked to render, never a template name.
     */
    public String getTemplatePath()
    {
        return StringUtils.join(components, PATH_SEPARATOR);
    }

    /**
     * @return the canonical cache and log form, {@code secure,Admin.vm}.
     */
    public String getCanonicalForm()
    {
        return StringUtils.join(components, COMPONENT_SEPARATOR);
    }

    /**
     * Two template names are equal if their canonical forms are equal.
     *
     * @param other the object to compare with.
     * @return true if the canonical forms are equal.
     */
    @Override
    public boolean equals(Object other)
    {
        if (this == other)
        {
            return true;
        }

        if (!(other instanceof TemplateName))
        {
            return false;
        }

        return getCanonicalForm().equals(((TemplateName) other).getCanonicalForm());
    }

    /**
     * @return the hash code of the canonical form.
     */
    @Override
    public int hashCode()
    {
        return Objects.hash(getCanonicalForm());
    }

    /**
     * @return the canonical form, used in log messages and cache keys.
     */
    @Override
    public String toString()
    {
        return getCanonicalForm();
    }
}
