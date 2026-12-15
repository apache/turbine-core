package org.apache.turbine.services.template.modules.screens.secure;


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


import org.apache.turbine.modules.screens.VelocitySecureScreen;
import org.apache.turbine.pipeline.PipelineData;
import org.apache.velocity.context.Context;

/**
 * A secure screen used by the template service tests to prove that the class
 * which is used to render a template is the class the mapper derived from the
 * template name, i.e. that {@code isAuthorized} runs for every spelling of the
 * template name.
 *
 * @author <a href="mailto:gk@apache.org">Georg Kallidis</a>
 * @version $Id$
 */
public class Admin
    extends VelocitySecureScreen
{
    /** Toggles the authorization result, set by the test. */
    public static boolean authorized = false;

    /** Number of authorization checks, reset by the test. */
    public static int isAuthorizedCalls = 0;

    /** Number of template builds, reset by the test. */
    public static int buildCalls = 0;

    /**
     * Resets the counters, called by the test.
     */
    public static void reset()
    {
        authorized = false;
        isAuthorizedCalls = 0;
        buildCalls = 0;
    }

    @Override
    protected void doBuildTemplate(PipelineData pipelineData, Context context)
        throws Exception
    {
        buildCalls++;
        context.put("admin", "admin-content");
    }

    @Override
    protected boolean isAuthorized(PipelineData pipelineData)
        throws Exception
    {
        isAuthorizedCalls++;
        return authorized;
    }
}
