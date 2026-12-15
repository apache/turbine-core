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


import org.apache.commons.lang3.StringUtils;
import org.apache.turbine.services.TurbineServices;
import org.apache.turbine.services.template.TemplateService;

/**
 * This is a mapper like the BaseMapper but it returns its
 * results with the extension of the template names passed or (if no
 * extension is passed), the default extension.
 *
 * @author <a href="mailto:hps@intermeta.de">Henning P. Schmiedehausen</a>
 * @version $Id$
 */

public abstract class BaseTemplateMapper
    extends BaseMapper
{
    /** A prefix which is used to separate the various template types (screen, layouts, navigation) */
    protected String prefix = "";

    /**
     * Default C'tor. If you use this C'tor, you must use
     * the bean setter to set the various properties needed for
     * this mapper before first usage.
     */
    public BaseTemplateMapper()
    {
        super();
    }

    /**
     * Get the Prefix value.
     * @return the Prefix value.
     */
    public String getPrefix()
    {
        return prefix;
    }

    /**
     * Set the Prefix value.
     * @param prefix The new Prefix value.
     */
    public void setPrefix(String prefix)
    {
        this.prefix = prefix;
    }

    /**
     * Returns the default name for the passed Template.
     * If the template has no extension, the default extension
     * is added.
     * If the template is empty, the default template is
     * returned.
     *
     * <p>The passed name is validated and in its canonical form (see
     * {@link BaseMapper#getMappedName(String)}), the extension is taken from
     * {@link TemplateName}.
     *
     * @param template The template name.
     *
     * @return the mapped default name for the template.
     */
    @Override
    public String getDefaultName(String template)
    {
        String res = super.getDefaultName(template);

        if (StringUtils.isEmpty(res))
        {
            return res;
        }

        // Does the default name component already have an extension?
        int lastSeparatorIndex = res.lastIndexOf(separator);
        String lastResComponent = (lastSeparatorIndex < 0) ? res : res.substring(lastSeparatorIndex + 1);

        if (lastResComponent.indexOf(TemplateName.EXTENSION_SEPARATOR) >= 0)
        {
            return res;
        }

        TemplateName name = TemplateName.parseOrNull(template);

        // Only the extension of the Template name component is interesting...
        if (name != null && name.getExtension() != null)
        {
            return res + TemplateName.EXTENSION_SEPARATOR + name.getExtension();
        }

        TemplateService templateService = (TemplateService)TurbineServices.getInstance().getService(TemplateService.SERVICE_NAME);

        return StringUtils.isNotEmpty(templateService.getDefaultExtension())
            ? res + TemplateService.EXTENSION_SEPARATOR + templateService.getDefaultExtension()
            : res;
    }
}
