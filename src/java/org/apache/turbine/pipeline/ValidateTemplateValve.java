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


import java.io.IOException;

import org.apache.commons.lang3.StringUtils;
import org.apache.turbine.log.Log;
import org.apache.turbine.services.template.mapper.TemplateName;
import org.apache.turbine.util.RunData;
import org.apache.turbine.util.TurbineException;
import org.apache.turbine.util.uri.URIConstants;

/**
 * This <b>optional</b> valve rejects an illegal {@code template} request parameter
 * before any module work is done, instead of letting the template mappers reject it
 * later.
 *
 * <p>It is <b>not</b> part of the default pipeline and has to be added to an
 * application pipeline explicitly, e.g. behind
 * {@link DetermineTargetValve}:
 *
 * <pre>
 * &lt;valve&gt;org.apache.turbine.pipeline.ValidateTemplateValve&lt;/valve&gt;
 * </pre>
 *
 * <p>The validation itself lives in {@link TemplateName} and is enforced by the
 * template mappers unconditionally; adding this valve only moves the error earlier
 * and cannot be used to disable the check.
 *
 * @author <a href="mailto:gk@apache.org">Georg Kallidis</a>
 * @version $Id$
 */
public class ValidateTemplateValve implements Valve
{
    /** Logging */
    private static final Log log = Log.getLog(ValidateTemplateValve.class);

    /**
     * @see org.apache.turbine.pipeline.Valve#invoke(PipelineData, ValveContext)
     */
    @Override
    public void invoke(PipelineData pipelineData, ValveContext context)
        throws IOException, TurbineException
    {
        RunData runData = pipelineData.getRunData();
        String target = runData.getParameters().getString(URIConstants.CGI_TEMPLATE_PARAM);

        if (StringUtils.isNotEmpty(target) && TemplateName.parse(target).isEmpty())
        {
            log.warn("Illegal template name ''{0}'' rejected by the pipeline",
                    TemplateName.sanitiseForLog(target));
            throw new TurbineException(URIConstants.CGI_TEMPLATE_PARAM + " has an invalid format");
        }

        // Pass control to the next Valve in the Pipeline
        context.invokeNext(pipelineData);
    }
}
