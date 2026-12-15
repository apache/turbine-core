package org.apache.turbine.services.template;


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
import static org.junit.Assert.assertNull;

import org.apache.turbine.services.TurbineServices;
import org.apache.turbine.test.BaseTestCase;
import org.apache.turbine.util.TurbineConfig;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Rejection behaviour of the template service: an illegal template name must never be
 * mapped to a class, a screen template or a layout template, and it must not raise an
 * exception either.
 *
 * @author <a href="mailto:gk@apache.org">Georg Kallidis</a>
 * @version $Id$
 */
public class TemplateNameAndMapperRejectionTest
    extends BaseTestCase
{
    private static TurbineConfig tc = null;
    private static TemplateService ts = null;

    @BeforeClass
    public static void setUp() throws Exception
    {
        tc = new TurbineConfig(".", "/conf/test/TemplateService.properties");
        tc.initialize();

        ts = (TemplateService) TurbineServices.getInstance().getService(TemplateService.SERVICE_NAME);
    }

    @AfterClass
    public static void tearDown() throws Exception
    {
        if (tc != null)
        {
            tc.dispose();
        }
    }

    @Test
    public void testIllegalNamesAreNotMapped() throws Exception
    {
        for (String templateName : new String[] { ",", ",,", "/", "//", "existing,", ",existing",
                "a,,b.vm", "..", "..,a.vm", "a,..,b.vm", "a,.,b.vm",
                "..,layouts,ExistPageWithLayout.vm", "secure,.Admin.vm", "a.b.C.vm", "a b.vm",
                "a\\b.vm", "a\u0000b.vm", "%2e", "existing,Page.vm.",
                "existing/Page.vm", "/existing/Page.vm", "existing//Page.vm",
                "./existing/Page.vm", "existing,PageWithClass.vm/" })
        {
            assertNull("screen class must not be mapped for <" + templateName + ">",
                    ts.getScreenName(templateName));
            assertNull("screen template must not be mapped for <" + templateName + ">",
                    ts.getScreenTemplateName(templateName));
            assertNull("layout template must not be mapped for <" + templateName + ">",
                    ts.getLayoutTemplateName(templateName));
            assertNull("layout class must not be mapped for <" + templateName + ">",
                    ts.getLayoutName(templateName));
            assertNull("navigation class must not be mapped for <" + templateName + ">",
                    ts.getNavigationName(templateName));
        }
    }

    @Test
    public void testOverlongNamesAreNotMapped() throws Exception
    {
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < 65; i++)
        {
            name.append('a');
        }
        String overlongComponent = name.append(".vm").toString();

        StringBuilder longName = new StringBuilder();
        while (longName.length() < 256)
        {
            longName.append("existing,");
        }
        String overlongName = longName.append("Page.vm").toString();

        for (String templateName : new String[] { overlongComponent, overlongName })
        {
            assertNull(ts.getScreenName(templateName));
            assertNull(ts.getScreenTemplateName(templateName));
            assertNull(ts.getLayoutTemplateName(templateName));
        }
    }

    @Test
    public void testNullAndEmptyAreNotMapped() throws Exception
    {
        for (String templateName : new String[] { null, "" })
        {
            assertNull(ts.getScreenName(templateName));
            assertNull(ts.getScreenTemplateName(templateName));
            assertNull(ts.getLayoutTemplateName(templateName));
        }
    }

    @Test
    public void testSlashSpellingsAreNotMapped() throws Exception
    {
        // a template name is not a path: the mapper would hand this to the engine as
        // "screens/existing//Page.vm", which a jar resource loader cannot resolve.
        for (String templateName : new String[] { "existing//Page.vm", "existing///Page.vm",
                "./existing/Page.vm", "/existing/Page.vm", "existing/Page.vm" })
        {
            assertNull("screen class must not be mapped for <" + templateName + ">",
                    ts.getScreenName(templateName));
        }

        assertNull("an illegal name must not fall back to the default screen",
                ts.getScreenName("no//such,Page.vm"));
    }

    @Test
    public void testLegalNamesAreStillMapped() throws Exception
    {
        assertEquals("existing.PageWithClass", ts.getScreenName("existing,PageWithClass.vm"));
        assertEquals("existing/Page.vm", ts.getScreenTemplateName("existing,Page.vm"));
        assertEquals("Default.vm", ts.getLayoutTemplateName("existing,Page.vm"));
    }
}
