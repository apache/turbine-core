package org.apache.turbine.pipeline;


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


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Vector;

import jakarta.servlet.ServletConfig;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.turbine.test.BaseTestCase;
import org.apache.turbine.util.RunData;
import org.apache.turbine.util.TurbineConfig;
import org.apache.turbine.util.TurbineException;
import org.apache.turbine.util.uri.URIConstants;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the optional {@link ValidateTemplateValve}: it rejects an illegal template
 * parameter before the pipeline does any work and lets a legal one pass.
 *
 * @author <a href="mailto:gk@apache.org">Georg Kallidis</a>
 * @version $Id$
 */
public class ValidateTemplateValveTest
    extends BaseTestCase
{
    private static TurbineConfig tc = null;

    @BeforeAll
    public static void init()
    {
        tc = new TurbineConfig(".", "/conf/test/CompleteTurbineResources.properties");
        tc.initialize();
    }

    @AfterAll
    public static void destroy()
    {
        tc.dispose();
    }

    @Test
    public void testLegalTemplatePasses() throws Exception
    {
        for (String template : new String[] { "Existing,Page.vm", "existing,Page.vm",
                "existing,PageWithClass.vm" })
        {
            ValveContext context = mock(ValveContext.class);

            new ValidateTemplateValve().invoke(pipelineData(template), context);

            verify(context, times(1)).invokeNext(any(PipelineData.class));
        }
    }

    @Test
    public void testIllegalTemplateIsRejected() throws Exception
    {
        for (String template : new String[] { "..,layouts,Default.vm", "a,,b.vm", "/", "a b.vm",
                "existing/Page.vm", "./existing/Page.vm", "existing//Page.vm",
                "/existing/Page.vm" })
        {
            ValveContext context = mock(ValveContext.class);

            TurbineException e = assertThrows(TurbineException.class,
                    () -> new ValidateTemplateValve().invoke(pipelineData(template), context),
                    "template <" + template + "> must be rejected");

            assertEquals("template has an invalid format", e.getMessage());
            verify(context, never()).invokeNext(any(PipelineData.class));
        }
    }

    @Test
    public void testMissingTemplatePasses() throws Exception
    {
        ValveContext context = mock(ValveContext.class);

        new ValidateTemplateValve().invoke(pipelineData(null), context);

        verify(context, times(1)).invokeNext(any(PipelineData.class));
    }

    /**
     * Builds a pipeline data object carrying the given template parameter.
     *
     * @param template the template parameter, may be null.
     * @return the pipeline data.
     * @throws Exception if the run data cannot be created.
     */
    private PipelineData pipelineData(String template) throws Exception
    {
        HttpServletRequest request = getMockRequest();
        HttpServletResponse response = mock(HttpServletResponse.class);
        ServletConfig config = mock(ServletConfig.class);

        Vector<String> names = new Vector<>();
        if (template != null)
        {
            names.add(URIConstants.CGI_TEMPLATE_PARAM);
            when(request.getParameterValues(URIConstants.CGI_TEMPLATE_PARAM))
                    .thenReturn(new String[] { template });
        }
        when(request.getParameterNames()).thenReturn(names.elements());

        return getRunData(request, response, config);
    }
}
