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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.fulcrum.security.model.turbine.entity.impl.TurbineUserImpl;
import org.apache.turbine.modules.PageLoader;
import org.apache.turbine.om.security.DefaultUserImpl;
import org.apache.turbine.om.security.User;
import org.apache.turbine.services.TurbineServices;
import org.apache.turbine.services.template.modules.screens.secure.Admin;
import org.apache.turbine.test.BaseTestCase;
import org.apache.turbine.util.RunData;
import org.apache.turbine.util.TurbineConfig;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * End to end test of the template name grammar: a template which is backed by a
 * {@code VelocitySecureScreen} must always reach that screen, for every spelling of
 * the template name, and a name which cannot be turned into a legal name must never
 * be mapped to any screen.
 *
 * @author <a href="mailto:gk@apache.org">Georg Kallidis</a>
 * @version $Id$
 */
public class SecureScreenTemplateTest
    extends BaseTestCase
{
    private static TurbineConfig tc = null;
    private static TemplateService ts = null;

    @BeforeClass
    public static void setUp() throws Exception
    {
        tc = new TurbineConfig(".", "/conf/test/CompleteTurbineResources.properties");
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
    public void testSecureClassIsFoundForTheCanonicalName()
        throws Exception
    {
        assertEquals("screen class", "secure.Admin", ts.getScreenName("secure,Admin.vm"));
        assertEquals("screen template", "secure/Admin.vm",
                ts.getScreenTemplateName("secure,Admin.vm"));
    }

    @Test
    public void testPathLikeSpellingsAreRejected() throws Exception
    {
        //
        // They used to map to the non-secure VelocityScreen, i.e. the authorization check of
        // the secure screen was skipped. They are not repaired into the canonical name either:
        // the mapped name would be handed to the engine as "screens//secure/Admin.vm", which
        // a jar resource loader cannot resolve. They are rejected.
        for (String variant : new String[] { "secure/Admin.vm", "./secure/Admin.vm",
                "secure//Admin.vm", "/secure/Admin.vm" })
        {
            assertNull("screen class for " + variant, ts.getScreenName(variant));
            assertNull("screen template for " + variant, ts.getScreenTemplateName(variant));
            assertNull("layout template for " + variant, ts.getLayoutTemplateName(variant));
        }
    }

    @Test
    public void testTraversalIsRejected() throws Exception
    {
        for (String variant : new String[] { "..,layouts,Admin.vm", "..,screens,existing,Page.vm",
                "secure,..,x.vm", "../layouts/Admin.vm" })
        {
            assertNull("screen class for " + variant, ts.getScreenName(variant));
            assertNull("screen template for " + variant, ts.getScreenTemplateName(variant));
            assertNull("layout template for " + variant, ts.getLayoutTemplateName(variant));
        }

        // the same file, reached by a legal name, is still found
        assertEquals("secure/Admin.vm", ts.getScreenTemplateName("secure,Admin.vm"));
    }

    @Test
    public void testUnauthorizedUserGetsNoOutput() throws Exception
    {
        Admin.reset();
        Admin.authorized = false;

        String output = render("secure,Admin.vm");

        assertEquals("isAuthorized must run", 1, Admin.isAuthorizedCalls);
        assertEquals("nothing must be built", 0, Admin.buildCalls);
        assertFalse("no screen content", output.contains("admin-content"));
        assertTrue("the layout must be rendered", output.contains("LAYOUT-A"));
    }

    @Test
    public void testAuthorizedUserGetsTheScreen()
        throws Exception
    {
        Admin.reset();
        Admin.authorized = true;

        String output = render("secure,Admin.vm");

        assertEquals("isAuthorized must run", 1, Admin.isAuthorizedCalls);
        assertEquals("the screen must be built once", 1, Admin.buildCalls);
        assertTrue("screen content", output.contains("admin-content"));
    }

    @Test
    public void testPathLikeSpellingNeverReachesTheScreen()
        throws Exception
    {
        Admin.reset();
        Admin.authorized = true;

        try
        {
            render("secure/Admin.vm");
            fail("a path like template name must not be rendered");
        }
        catch (Exception expected)
        {
            // the page fails closed, it does not render the screen
        }

        assertEquals("isAuthorized must not run", 0, Admin.isAuthorizedCalls);
        assertEquals("the screen must not be built", 0, Admin.buildCalls);
    }

    /**
     * Renders the given template name through the Velocity page module and returns
     * the bytes written to the response.
     *
     * @param templateName the template parameter to request.
     * @return what was written to the response.
     * @throws Exception if the page fails.
     */
    private String render(String templateName) throws Exception
    {
        HttpServletRequest request = getMockRequest();
        HttpServletResponse response = mock(HttpServletResponse.class);
        ServletConfig config = mock(ServletConfig.class);

        ByteArrayOutputStream written = new ByteArrayOutputStream();
        when(response.getOutputStream()).thenReturn(new ByteArrayOutputStreamServletOutputStream(written));

        RunData runData = getRunData(request, response, config);
        User tu = new DefaultUserImpl(new TurbineUserImpl());
        tu.setName("username");
        tu.setHasLoggedIn(Boolean.TRUE);
        runData.setUser(tu);
        // the template parameter is what the request would carry
        runData.setScreenTemplate(templateName);
        runData.setAction("VelocityActionDoesNothing");

        PageLoader pageLoader = PageLoader.getInstance();
        pageLoader.exec(runData, "VelocityPage");

        return written.toString(StandardCharsets.UTF_8.name());
    }

    /**
     * A {@link ServletOutputStream} which writes into a {@link ByteArrayOutputStream}.
     */
    private static final class ByteArrayOutputStreamServletOutputStream
        extends ServletOutputStream
    {
        private final ByteArrayOutputStream delegate;

        ByteArrayOutputStreamServletOutputStream(ByteArrayOutputStream delegate)
        {
            this.delegate = delegate;
        }

        @Override
        public void write(int b)
        {
            delegate.write(b);
        }

        @Override
        public void setWriteListener(WriteListener writeListener)
        {
            // not used in tests
        }

        @Override
        public boolean isReady()
        {
            return true;
        }
    }
}
