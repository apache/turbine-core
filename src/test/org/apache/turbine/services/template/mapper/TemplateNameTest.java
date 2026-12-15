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


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.junit.Test;

/**
 * Tests the template name grammar (R1 to R8 of the specification).
 *
 * <p>This is a plain unit test, no Turbine services are needed.
 *
 * @author <a href="mailto:gk@apache.org">Georg Kallidis</a>
 * @version $Id$
 */
public class TemplateNameTest
{
    private static TemplateName parse(String raw)
    {
        Optional<TemplateName> parsed = TemplateName.parse(raw);
        assertTrue("name should be accepted: " + TemplateName.sanitiseForLog(raw), parsed.isPresent());
        return parsed.get();
    }

    private static void assertRejected(String raw)
    {
        assertFalse("name should be rejected: " + TemplateName.sanitiseForLog(raw),
                TemplateName.parse(raw).isPresent());
        assertNull("parseOrNull should return null: " + TemplateName.sanitiseForLog(raw),
                TemplateName.parseOrNull(raw));
    }

    // ---------------------------------------------------------------- accepted

    @Test
    public void testCanonicalName()
    {
        TemplateName name = parse("secure,Admin.vm");

        assertEquals(Arrays.asList("secure", "Admin.vm"), name.getComponents());
        assertEquals("vm", name.getExtension());
        assertEquals("secure.Admin", name.getClassName());
        assertEquals("secure/Admin.vm", name.getTemplatePath());
        assertEquals("secure,Admin.vm", name.getCanonicalForm());
        assertEquals("secure,Admin.vm", name.toString());
    }

    @Test
    public void testSlashIsNotASeparator()
    {
        for (String variant : new String[] { "secure/Admin.vm", "./secure/Admin.vm",
                "secure//Admin.vm", "/secure/Admin.vm", "//secure/Admin.vm", "secure/Admin.vm/",
                "secure\\Admin.vm" })
        {
            assertRejected(variant);
        }
    }

    @Test
    public void testSingleComponent()
    {
        TemplateName name = parse("Admin.vm");

        assertEquals(Arrays.asList("Admin.vm"), name.getComponents());
        assertEquals("vm", name.getExtension());
        assertEquals("Admin", name.getClassName());
        assertEquals("Admin.vm", name.getTemplatePath());
    }

    @Test
    public void testManyComponents()
    {
        TemplateName name = parse("existing,dflt,onelevel,twolevel,PageWithClass.vm");

        assertEquals(5, name.getComponents().size());
        assertEquals("existing.dflt.onelevel.twolevel.PageWithClass", name.getClassName());
        assertEquals("existing/dflt/onelevel/twolevel/PageWithClass.vm", name.getTemplatePath());
        assertEquals("existing,dflt,onelevel,twolevel,PageWithClass.vm", name.getCanonicalForm());
    }

    @Test
    public void testWithoutExtension()
    {
        TemplateName name = parse("secure,Admin");

        assertNull(name.getExtension());
        assertEquals("secure.Admin", name.getClassName());
        assertEquals("secure/Admin", name.getTemplatePath());
        assertEquals("secure,Admin", name.getCanonicalForm());
    }

    @Test
    public void testExtensionlessNamesStayLegal()
    {
        assertEquals("existing.dflt.Page", parse("existing,dflt,Page").getClassName());
        assertEquals(Arrays.asList("Existing", "Page"), parse("Existing,Page").getComponents());
    }

    @Test
    public void testAllowedCharacters()
    {
        TemplateName name = parse("a-B_c,Page-1_2.VM2");

        assertEquals("a-B_c.Page-1_2", name.getClassName());
        assertEquals("VM2", name.getExtension());
    }

    @Test
    public void testMaximumLengths()
    {
        String component = StringUtils.repeat("a", TemplateName.MAX_COMPONENT_LENGTH);

        assertEquals(component, parse(component).getClassName());

        // 3 components of 63 chars plus 2 separators and an extension
        String longComponent = StringUtils.repeat("b", 63);
        String longName = longComponent + "," + longComponent + "," + StringUtils.repeat("c", 60) + ".vm";

        assertTrue(longName.length() <= TemplateName.MAX_LENGTH);
        assertEquals(3, parse(longName).getComponents().size());
    }

    @Test
    public void testSanitiseForLog()
    {
        assertEquals("null", TemplateName.sanitiseForLog(null));
        assertEquals("a?b", TemplateName.sanitiseForLog("a\u0001b"));
        assertTrue(TemplateName.sanitiseForLog(StringUtils.repeat("x", 300)).length() <= 64);
    }

    @Test
    public void testEqualityIsOnCanonicalForm()
    {
        assertTrue(parse("secure,Admin.vm").equals(parse("secure,Admin.vm")));
        assertFalse(parse("secure,Admin.vm").equals(parse("secure,Admin.html")));
        assertFalse(parse("secure,Admin.vm").equals("secure,Admin.vm"));
    }

    // ---------------------------------------------------------------- rejected

    @Test
    public void testNullAndEmpty()
    {
        assertFalse(TemplateName.parse(null).isPresent());
        assertRejected("");
    }

    @Test
    public void testWhitespace()
    {
        assertRejected(" ");
        assertRejected(" a,b.vm");
        assertRejected("a,b.vm ");
        assertRejected("a b.vm");
        assertRejected("a,\tb.vm");
        assertRejected("a,\nb.vm");
    }

    @Test
    public void testEmptyComponentsOfTheCanonicalForm()
    {
        assertRejected(",");
        assertRejected(",,");
        assertRejected("a,,b.vm");
        assertRejected("existing,");
        assertRejected(",existing,Page.vm");
        assertRejected("secure,Admin.vm,");
    }

    @Test
    public void testOnlySeparators()
    {
        assertRejected("/");
        assertRejected("//");
        assertRejected("./");
    }

    @Test
    public void testPathSeparatorIsRejected()
    {
        // a template name is not a path: the mapper would hand this to the engine
        // as "screens//secure/Admin.vm", which a jar resource loader cannot resolve.
        assertRejected("secure/Admin.vm");
        assertRejected("secure,Admin.vm/");
        assertRejected("/secure,Admin.vm");
        assertRejected("../layouts/Default.vm");
        assertRejected("layouts/Default.vm");
    }

    @Test
    public void testPathTraversal()
    {
        assertRejected("..");
        assertRejected(".");
        assertRejected("..,layouts,Default.vm");
        assertRejected("../layouts/Default.vm");
        assertRejected("..,screens,existing,Page.vm");
        assertRejected("secure,..,x.vm");
        assertRejected("a,..,b.vm");
        assertRejected("a,.,b.vm");
    }

    @Test
    public void testHiddenComponent()
    {
        assertRejected(".existing,Page.vm");
        assertRejected("a,./b.vm");
        assertRejected("secure/.Admin.vm");
        assertRejected("a,.b.vm");
        assertRejected("Admin.");
        assertRejected("secure,Admin.vm.");
    }

    @Test
    public void testIllegalDots()
    {
        assertRejected("a.b.C.vm");
        assertRejected("a.b,C.vm");
        assertRejected("Page.WithClass.vm");
    }

    @Test
    public void testIllegalCharacters()
    {
        assertRejected("%2e");
        assertRejected("a%2cb.vm");
        assertRejected("a\\b.vm");
        assertRejected("a\\b");
        assertRejected("a\u0000");
        assertRejected("a\u0000b.vm");
        assertRejected("a+b.vm");
        assertRejected("a:b.vm");
        assertRejected("a;b.vm");
        assertRejected("a$b.vm");
        assertRejected("\u00e4.vm");
    }

    @Test
    public void testIllegalExtension()
    {
        assertRejected("Admin.v-m");
        assertRejected("Admin.v m");
        assertRejected("Admin.v.m");
    }

    @Test
    public void testTooLong()
    {
        assertRejected(StringUtils.repeat("a", TemplateName.MAX_COMPONENT_LENGTH + 1));
        assertRejected(StringUtils.repeat("a", TemplateName.MAX_LENGTH + 1));

        String component = StringUtils.repeat("a", TemplateName.MAX_COMPONENT_LENGTH);
        String tooLong = component + "," + component + "," + component + "," + component + ".vm";

        assertTrue(tooLong.length() > TemplateName.MAX_LENGTH);
        assertRejected(tooLong);
    }
}
