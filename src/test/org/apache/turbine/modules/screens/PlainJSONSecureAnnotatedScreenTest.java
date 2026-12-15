package org.apache.turbine.modules.screens;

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

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Proxy;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.fulcrum.security.model.turbine.TurbineAccessControlList;
import org.apache.turbine.annotation.TurbineRequiredPermission;
import org.apache.turbine.annotation.TurbineRequiredRole;
import org.apache.turbine.pipeline.PipelineData;
import org.apache.turbine.util.RunData;
import org.junit.jupiter.api.Test;

/**
 * Tests the annotation based security check of {@link PlainJSONSecureAnnotatedScreen}.
 */
public class PlainJSONSecureAnnotatedScreenTest
{
    /** a screen which requires a permission */
    @TurbineRequiredPermission("admin")
    static class ProtectedScreen extends PlainJSONSecureAnnotatedScreen
    {
        // use the inherited doOutput
    }

    /** a screen which requires a group scoped role on the overriding method */
    static class ProtectedOverrideScreen extends PlainJSONSecureAnnotatedScreen
    {
        @Override
        @TurbineRequiredRole(value = "admin", group = "grp")
        public void doOutput(PipelineData pipelineData) throws Exception
        {
            super.doOutput(pipelineData);
        }
    }

    /** a screen without any restriction */
    static class OpenScreen extends PlainJSONSecureAnnotatedScreen
    {
        // use the inherited doOutput
    }

    private static final String JSON = "{\"key\":\"value\"}";

    /**
     * Create an ACL which either grants or denies every role and permission, with or without a group.
     *
     * @param granted <code>true</code> to grant everything, <code>false</code> to deny everything
     * @return the ACL
     */
    private static TurbineAccessControlList<?> acl(boolean granted)
    {
        return (TurbineAccessControlList<?>) Proxy.newProxyInstance(
                TurbineAccessControlList.class.getClassLoader(),
                new Class<?>[] { TurbineAccessControlList.class },
                (proxy, method, args) -> switch (method.getName()) {
                    case "hasRole", "hasPermission" -> Boolean.valueOf(granted);
                    case "toString" -> "acl(granted=" + granted + ")";
                    case "hashCode" -> Integer.valueOf(System.identityHashCode(proxy));
                    case "equals" -> Boolean.valueOf(proxy == args[0]);
                    default -> null;
                });
    }

    /**
     * Create a run data which writes into the given buffer.
     *
     * @param out the buffer receiving the output
     * @param acl the ACL of the user, may be <code>null</code>
     * @return the run data
     */
    private static RunData runData(ByteArrayOutputStream out, TurbineAccessControlList<?> acl)
    {
        final HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(
                HttpServletResponse.class.getClassLoader(),
                new Class<?>[] { HttpServletResponse.class },
                (proxy, method, args) -> "getOutputStream".equals(method.getName()) ? outputStream(out) : null);

        return (RunData) Proxy.newProxyInstance(
                RunData.class.getClassLoader(),
                new Class<?>[] { RunData.class },
                (proxy, method, args) -> switch (method.getName()) {
                    case "getACL" -> acl;
                    case "getMessage" -> JSON;
                    case "getResponse" -> response;
                    case "toString" -> "runData";
                    case "hashCode" -> Integer.valueOf(System.identityHashCode(proxy));
                    case "equals" -> Boolean.valueOf(proxy == args[0]);
                    default -> null;
                });
    }

    /**
     * Create pipeline data for a run data which writes into the given buffer.
     *
     * @param out the buffer receiving the output
     * @param acl the ACL of the user, may be <code>null</code>
     * @return the pipeline data
     */
    private static PipelineData pipelineData(ByteArrayOutputStream out, TurbineAccessControlList<?> acl)
    {
        final RunData data = runData(out, acl);

        return (PipelineData) Proxy.newProxyInstance(
                PipelineData.class.getClassLoader(),
                new Class<?>[] { PipelineData.class },
                (proxy, method, args) -> switch (method.getName()) {
                    case "getRunData" -> data;
                    case "toString" -> "pipelineData";
                    case "hashCode" -> Integer.valueOf(System.identityHashCode(proxy));
                    case "equals" -> Boolean.valueOf(proxy == args[0]);
                    default -> null;
                });
    }

    /**
     * Create an output stream writing into the given buffer.
     *
     * @param out the buffer receiving the output
     * @return the output stream
     */
    private static ServletOutputStream outputStream(ByteArrayOutputStream out)
    {
        return new ServletOutputStream()
        {
            @Override
            public void write(int b)
            {
                out.write(b);
            }

            @Override
            public boolean isReady()
            {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener writeListener)
            {
                // not used
            }
        };
    }

    @Test
    public void testPermissionIsNotEnoughForDeniedUser() throws Exception
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        new ProtectedScreen().doOutput(pipelineData(out, acl(false)));

        assertEquals("", out.toString(), "no output expected for an unprivileged user");
    }

    @Test
    public void testPermissionIsEnoughForPrivilegedUser() throws Exception
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        new ProtectedScreen().doOutput(pipelineData(out, acl(true)));

        assertEquals(JSON, out.toString(), "the JSON output is expected for a privileged user");
    }

    @Test
    public void testOverridingMethodAnnotationIsHonoured() throws Exception
    {
        ByteArrayOutputStream denied = new ByteArrayOutputStream();
        new ProtectedOverrideScreen().doOutput(pipelineData(denied, acl(false)));
        assertEquals("", denied.toString(), "no output expected for an unprivileged user");

        ByteArrayOutputStream granted = new ByteArrayOutputStream();
        new ProtectedOverrideScreen().doOutput(pipelineData(granted, acl(true)));
        assertEquals(JSON, granted.toString(), "the JSON output is expected for a privileged user");
    }

    @Test
    public void testMissingAclIsDenied() throws Exception
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        new ProtectedScreen().doOutput(pipelineData(out, null));

        assertEquals("", out.toString(), "no output expected without an ACL");
    }

    @Test
    public void testUnannotatedScreenIsAllowed() throws Exception
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        new OpenScreen().doOutput(pipelineData(out, acl(false)));

        assertEquals(JSON, out.toString(), "an unannotated screen is allowed for any authenticated user");
    }
}
