package org.apache.turbine.annotation;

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
/*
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.List;

import org.apache.commons.configuration2.Configuration;
import org.apache.fulcrum.factory.FactoryService;
import org.apache.fulcrum.security.UserManager;
import org.apache.fulcrum.security.entity.Role;
import org.apache.fulcrum.security.model.turbine.TurbineAccessControlList;
import org.apache.turbine.annotation.AnnotationProcessor.ConditionType;
import org.apache.turbine.modules.Screen;
import org.apache.turbine.modules.ScreenLoader;
import org.apache.turbine.services.assemblerbroker.AssemblerBrokerService;
import org.apache.turbine.services.localization.LocalizationTool;
import org.apache.turbine.services.security.SecurityService;
import org.apache.turbine.util.RunData;
import org.apache.turbine.util.TurbineConfig;
import org.apache.turbine.util.TurbineException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests the various annotations
 *
 * @author <a href="mailto:tv@apache.org">Thomas Vandahl</a>
 */
public class AnnotationProcessorTest
{
    private static TurbineConfig tc;

    @TurbineConfiguration
    private Configuration completeConfiguration = null;

    @TurbineConfiguration("serverdata.default")
    private Configuration serverdataDefaultConfiguration = null;

    @TurbineConfiguration("module.cache")
    private boolean moduleCache = true;

    @TurbineConfiguration("action.cache.size")
    private int actionCacheSize = 0;

    @TurbineConfiguration("template.homepage")
    private String templateHomepage;

    @TurbineConfiguration("module.packages")
    private List<String> modulePackages;

    @TurbineConfiguration("does.not.exist")
    private long notModified = 1;

    @TurbineLoader(Screen.class)
    private ScreenLoader screenLoader;

    @TurbineService
    private AssemblerBrokerService asb;
    
    /** a Fulcrum userManager */
    @TurbineService
    private UserManager userManager;
    
    @TurbineService
    private SecurityService security;

    @TurbineService
    private FactoryService factory;
    
    @TurbineTool(LocalizationTool.class)
    private LocalizationTool lt;

    @BeforeAll
    public static void init() throws Exception
    {
        tc = new TurbineConfig(".", "/conf/test/CompleteTurbineResources.properties");
        tc.initialize();
    }

    @AfterAll
    public static void destroy()
        throws Exception
    {
        tc.dispose();
    }

    @BeforeEach
    public void setUpBefore() throws Exception
    {
        // do nothing
    }

    @Test
    public void testProcess() throws Exception
    {
        AnnotationProcessor.process(this);

        assertNotNull(completeConfiguration);
        assertFalse(completeConfiguration.getBoolean("module.cache", true));

        assertNotNull(serverdataDefaultConfiguration);
        assertEquals(80, serverdataDefaultConfiguration.getInt("serverPort"));

        assertFalse(moduleCache);
        assertEquals(20, actionCacheSize);
        assertEquals("Index.vm", templateHomepage);
        assertNotNull(modulePackages);
        assertEquals(3, modulePackages.size());
        assertEquals("org.apache.turbine.services.template.modules", modulePackages.get(1));
        assertEquals(1, notModified);

        assertNotNull(screenLoader);
        assertNotNull(asb);
        assertNotNull(factory);
        
        assertNotNull(userManager);
        assertNotNull(security);
        assertNotNull(lt);
        // although you need to initialize with context in lt.init(getRunData());

    }

    @TurbineRequiredRole({"user","admin"})
    public void guardedMethoded() {
        // do nothing
    }

    @Test
    public void testRequiredRoleMethodProcess() throws Exception
    {
        RunData data = mock(RunData.class);
        TurbineAccessControlList<?> acl = mock(TurbineAccessControlList.class);
        Role role = mock(Role.class);
        when(role.getName()).thenReturn( "user" );
        // Group group = mock(Group.class);
        when(acl.hasRole( role.getName() )).thenReturn( Boolean.TRUE );
        when(data.getACL()).thenReturn(acl );

        Method[] methods = getClass().getMethods();
        for (Method m : methods) {
            if (m.getName().equals( "guardedMethoded" )) {
                assertTrue( AnnotationProcessor.isAuthorized( m, (TurbineAccessControlList<?>)data.getACL(), ConditionType.ANY ));
                assertFalse( AnnotationProcessor.isAuthorized( m, (TurbineAccessControlList<?>)data.getACL(), ConditionType.COMPOUND ));
            }
        }
    }

    @TurbineRequiredRole({"admin"})
    public void guardedMethodedAdmin() {
        // do nothing
    }

    @Test
    public void testRequiredRoleAdminMethodProcess() throws Exception
    {
        RunData data = mock(RunData.class);
        TurbineAccessControlList<?> acl = mock(TurbineAccessControlList.class);
        Role role = mock(Role.class);
        when(role.getName()).thenReturn( "user" );
        // Group group = mock(Group.class);
        when(acl.hasRole( role.getName() )).thenReturn( Boolean.TRUE );
        when(data.getACL()).thenReturn(acl );

        Method[] methods = getClass().getMethods();
        for (Method m : methods) {
            if (m.getName().equals( "guardedMethodedAdmin" )) {
                assertFalse( AnnotationProcessor.isAuthorized( m, (TurbineAccessControlList<?>)data.getACL(), ConditionType.ANY ));
            }
        }
    }

    public void unguardedMethoded() {
        // do nothing
    }
    @Test
    public void testUnguardedMethodWProcessDefault() throws Exception
    {
        RunData data = mock(RunData.class);
        TurbineAccessControlList<?> acl = mock(TurbineAccessControlList.class);
        Role role = mock(Role.class);
        when(role.getName()).thenReturn( "user" );
        // Group group = mock(Group.class);
        when(acl.hasRole( role.getName() )).thenReturn( Boolean.FALSE );
        when(data.getACL()).thenReturn(acl );

        Method[] methods = getClass().getMethods();
        for (Method m : methods) {
            if (m.getName().equals( "unguardedMethoded" )) {
                // default is true, if not annotated
                assertTrue( AnnotationProcessor.isAuthorized( m, (TurbineAccessControlList<?>)data.getACL(), ConditionType.ANY ));
            }
        }
    }

    @TurbineRequiredPermission("admin")
    public void guardedMethodedPermission() {
        // do nothing
    }

    @TurbineRequiredPermission(value = "admin", group = "grp")
    public void guardedMethodedPermissionGroup() {
        // do nothing
    }

    @TurbineRequiredRole(value = "admin", group = "grp")
    public void guardedMethodedRoleGroup() {
        // do nothing
    }

    @TurbineRequiredRole({})
    public void guardedMethodedEmpty() {
        // do nothing
    }

    @TurbineRequiredRole("admin")
    @TurbineRequiredPermission("other")
    public void guardedMethodedMixed() {
        // do nothing
    }

    /**
     * Access to this method is restricted by the class level annotation only.
     */
    @TurbineRequiredPermission("admin")
    public static class ClassAnnotated
    {
        public void unannotatedMethod()
        {
            // do nothing
        }
    }

    /**
     * Base class providing the method for the class level annotation test.
     */
    public static class OwnerBase
    {
        public void plainMethod()
        {
            // do nothing
        }
    }

    /**
     * Subclass restricted by a class level annotation, the method is inherited.
     */
    @TurbineRequiredPermission("admin")
    public static class OwnerSubclass extends OwnerBase
    {
        // inherits plainMethod
    }

    /**
     * Base class whose declaration of the method is annotated.
     */
    public static class AnnotatedBase
    {
        @TurbineRequiredRole(value = "admin", group = "grp")
        public void overriddenMethod()
        {
            // do nothing
        }
    }

    /**
     * Subclass overriding the method without any annotation of its own.
     */
    public static class OverridingSubclass extends AnnotatedBase
    {
        @Override
        public void overriddenMethod()
        {
            // do nothing
        }
    }

    /**
     * Create an ACL which denies every role and permission, with or without a group.
     *
     * @return the ACL
     */
    private TurbineAccessControlList<?> denyingAcl()
    {
        TurbineAccessControlList<?> acl = mock(TurbineAccessControlList.class);
        when(acl.hasRole(anyString())).thenReturn(Boolean.FALSE);
        when(acl.hasRole(anyString(), anyString())).thenReturn(Boolean.FALSE);
        when(acl.hasPermission(anyString())).thenReturn(Boolean.FALSE);
        when(acl.hasPermission(anyString(), anyString())).thenReturn(Boolean.FALSE);
        return acl;
    }

    /**
     * Create an ACL which grants every role and permission, with or without a group.
     *
     * @return the ACL
     */
    private TurbineAccessControlList<?> grantingAcl()
    {
        TurbineAccessControlList<?> acl = mock(TurbineAccessControlList.class);
        when(acl.hasRole(anyString())).thenReturn(Boolean.TRUE);
        when(acl.hasRole(anyString(), anyString())).thenReturn(Boolean.TRUE);
        when(acl.hasPermission(anyString())).thenReturn(Boolean.TRUE);
        when(acl.hasPermission(anyString(), anyString())).thenReturn(Boolean.TRUE);
        return acl;
    }

    /**
     * Get the method of the given name from this test class.
     *
     * @param name the method name
     * @return the method
     * @throws NoSuchMethodException if the method does not exist
     */
    private Method method(String name) throws NoSuchMethodException
    {
        return getClass().getMethod(name);
    }

    @Test
    public void testRequiredPermissionDeniedInAnyMode() throws Exception
    {
        TurbineAccessControlList<?> acl = denyingAcl();

        assertFalse(AnnotationProcessor.isAuthorized(method("guardedMethodedPermission"), acl, ConditionType.ANY));
        assertFalse(AnnotationProcessor.isAuthorized(method("guardedMethodedPermission"), acl, ConditionType.COMPOUND));
    }

    @Test
    public void testRequiredPermissionAllowedInAnyMode() throws Exception
    {
        TurbineAccessControlList<?> acl = grantingAcl();

        assertTrue(AnnotationProcessor.isAuthorized(method("guardedMethodedPermission"), acl, ConditionType.ANY));
        assertTrue(AnnotationProcessor.isAuthorized(method("guardedMethodedPermission"), acl, ConditionType.COMPOUND));
    }

    @Test
    public void testRequiredPermissionGroupDeniedInAnyMode() throws Exception
    {
        TurbineAccessControlList<?> acl = denyingAcl();

        assertFalse(AnnotationProcessor.isAuthorized(method("guardedMethodedPermissionGroup"), acl, ConditionType.ANY));
        assertFalse(AnnotationProcessor.isAuthorized(method("guardedMethodedPermissionGroup"), acl, ConditionType.COMPOUND));
    }

    @Test
    public void testRequiredPermissionGroupAllowedInAnyMode() throws Exception
    {
        TurbineAccessControlList<?> acl = grantingAcl();

        assertTrue(AnnotationProcessor.isAuthorized(method("guardedMethodedPermissionGroup"), acl, ConditionType.ANY));
        assertTrue(AnnotationProcessor.isAuthorized(method("guardedMethodedPermissionGroup"), acl, ConditionType.COMPOUND));
    }

    @Test
    public void testRequiredRoleGroupDeniedInAnyMode() throws Exception
    {
        TurbineAccessControlList<?> acl = denyingAcl();

        assertFalse(AnnotationProcessor.isAuthorized(method("guardedMethodedRoleGroup"), acl, ConditionType.ANY));
        assertFalse(AnnotationProcessor.isAuthorized(method("guardedMethodedRoleGroup"), acl, ConditionType.COMPOUND));
    }

    @Test
    public void testRequiredRoleGroupAllowedInAnyMode() throws Exception
    {
        TurbineAccessControlList<?> acl = grantingAcl();

        assertTrue(AnnotationProcessor.isAuthorized(method("guardedMethodedRoleGroup"), acl, ConditionType.ANY));
        assertTrue(AnnotationProcessor.isAuthorized(method("guardedMethodedRoleGroup"), acl, ConditionType.COMPOUND));
    }

    @Test
    public void testEmptyAnnotationValue() throws Exception
    {
        TurbineAccessControlList<?> acl = denyingAcl();
        Method empty = method("guardedMethodedEmpty");

        // an empty value can never be matched, so it must not open up the method in ANY mode
        assertFalse(AnnotationProcessor.isAuthorized(empty, acl, ConditionType.ANY));
        // COMPOUND semantics are unchanged (vacuous truth)
        assertTrue(AnnotationProcessor.isAuthorized(empty, acl, ConditionType.COMPOUND));
    }

    @Test
    public void testMixedAnnotationsInAnyMode() throws Exception
    {
        TurbineAccessControlList<?> acl = mock(TurbineAccessControlList.class);
        when(acl.hasRole(anyString())).thenReturn(Boolean.FALSE);
        when(acl.hasPermission(anyString())).thenReturn(Boolean.FALSE);
        // the role is not held, but the permission is
        when(acl.hasPermission("other")).thenReturn(Boolean.TRUE);

        Method mixed = method("guardedMethodedMixed");

        // ANY: one match is enough, the role must not short-circuit the check
        assertTrue(AnnotationProcessor.isAuthorized(mixed, acl, ConditionType.ANY));
        // COMPOUND: both must match
        assertFalse(AnnotationProcessor.isAuthorized(mixed, acl, ConditionType.COMPOUND));
    }

    @Test
    public void testClassLevelAnnotationIsHonoured() throws Exception
    {
        Method unannotated = ClassAnnotated.class.getMethod("unannotatedMethod");

        assertFalse(AnnotationProcessor.isAuthorized(unannotated, denyingAcl(), ConditionType.ANY));
        assertTrue(AnnotationProcessor.isAuthorized(unannotated, grantingAcl(), ConditionType.ANY));
    }

    @Test
    public void testOverriddenDeclarationAnnotationIsHonoured() throws Exception
    {
        Method overridden = OverridingSubclass.class.getMethod("overriddenMethod");

        assertFalse(AnnotationProcessor.isAuthorized(overridden, denyingAcl(), ConditionType.ANY));
        assertTrue(AnnotationProcessor.isAuthorized(overridden, grantingAcl(), ConditionType.ANY));
    }

    @Test
    public void testClassLevelAnnotationOfOwnerIsHonoured() throws Exception
    {
        Method inherited = OwnerBase.class.getMethod("plainMethod");

        // the declaring class is not annotated
        assertTrue(AnnotationProcessor.isAuthorized(inherited, denyingAcl(), ConditionType.ANY));

        // the concrete class is annotated, so the access is restricted
        assertFalse(AnnotationProcessor.isAuthorized(OwnerSubclass.class, inherited, denyingAcl(), ConditionType.ANY));
        assertTrue(AnnotationProcessor.isAuthorized(OwnerSubclass.class, inherited, grantingAcl(), ConditionType.ANY));
    }

    @Test
    public void testNullAclIsDenied() throws Exception
    {
        assertFalse(AnnotationProcessor.isAuthorized(method("guardedMethodedPermission"), null, ConditionType.ANY));
        // an unannotated method is not restricted at all
        assertTrue(AnnotationProcessor.isAuthorized(method("unguardedMethoded"), null, ConditionType.ANY));
    }

    //@Disabled("For performance tests only")
    @Tag("performance") // ignore in surefire, activating seems to be still buggy ?
    @Test
    public void testProcessingPerformance() throws TurbineException
    {
        long startTime = System.currentTimeMillis();

        for (int i = 0; i < 100000; i++)
        {
            AnnotationProcessor.process(this);
        }

        System.out.println(System.currentTimeMillis() - startTime);
    }

}
