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

import java.lang.reflect.Method;

import org.apache.fulcrum.security.model.turbine.TurbineAccessControlList;
import org.apache.turbine.annotation.AnnotationProcessor;
import org.apache.turbine.annotation.AnnotationProcessor.ConditionType;
import org.apache.turbine.annotation.TurbineRequiredPermission;
import org.apache.turbine.annotation.TurbineRequiredRole;
import org.apache.turbine.log.Log;
import org.apache.turbine.pipeline.PipelineData;
import org.apache.turbine.util.RunData;

public class PlainJSONSecureAnnotatedScreen extends PlainJSONScreen
{
    /** Logging */
    private static final Log log = Log.getLog(PlainJSONSecureAnnotatedScreen.class);

    /**
     * This method overrides the method in JSONScreen to perform a security
     * check prior to producing the output.
     *
     * @param pipelineData Turbine information.
     * @throws Exception a generic exception.
     */
    @Override
    public void doOutput(PipelineData pipelineData) throws Exception
    {
        if (isAuthorized(pipelineData))
        {
            super.doOutput(pipelineData);
        }
    }

    /**
     * Use this method to perform the necessary security check with Turbine annotations {@link TurbineRequiredRole} and
     * {@link TurbineRequiredPermission} in a newly overridden {@link #doOutput(PipelineData)} method.
     *
     * <p>The annotations are read from the {@link #doOutput(PipelineData)} method of the concrete screen class, from an
     * overridden declaration of the same signature and from the class level annotations of the class hierarchy, see
     * {@link AnnotationProcessor#isAuthorized(Class, java.lang.reflect.AccessibleObject,
     * TurbineAccessControlList, ConditionType)}. At least one of the required roles or permissions must be held.
     * A screen without any such annotation is allowed for every user which has an access control list, i.e. for every
     * authenticated user. This is the documented behaviour of {@link PlainJSONScreen}, use one of the annotations to
     * actually restrict the screen.</p>
     *
     * @param pipelineData Turbine information.
     * @return <code>true</code> if the user is authorized to access the screen, which requires a populated ACL. If one
     * or more roles or permissions are required, the user must hold at least one of them.
     * @throws Exception A generic exception.
     */
    protected boolean isAuthorized(PipelineData pipelineData) throws Exception {
        RunData data = pipelineData.getRunData();

        if (data == null || data.getACL() == null) {
            log.debug("No access control list available for {}, denying access", getClass().getName());
            return false;
        }

        try {
            // the concrete method which performs the output, so that annotations on an
            // overriding screen method are taken into account
            Method doOutput = getClass().getMethod("doOutput", PipelineData.class);

            return AnnotationProcessor.isAuthorized(getClass(), doOutput,
                    (TurbineAccessControlList<?>) data.getACL(), ConditionType.ANY);
        }
        catch (NoSuchMethodException e) {
            log.warn("No public doOutput(PipelineData) found on {}, denying access", getClass().getName(), e);
            return false;
        }
    }
}
