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
import static org.junit.Assert.assertNull;

import org.junit.Before;
import org.junit.Test;

/**
 * Tests the validation and the canonical caching of {@link BaseMapper}.
 *
 * <p>This is a plain unit test, no Turbine services are needed: the mapper under
 * test only records what {@link BaseMapper#getMappedName(String)} passes to
 * {@link BaseMapper#doMapping(String)}.
 *
 * @author <a href="mailto:gk@apache.org">Georg Kallidis</a>
 * @version $Id$
 */
public class BaseMapperTest
{
    /** A mapper which just echoes the name it got, so the canonical form can be asserted. */
    static class RecordingMapper
        extends BaseMapper
    {
        private int calls = 0;

        @Override
        public String doMapping(String template)
        {
            calls++;
            return "mapped:" + template;
        }
    }

    private RecordingMapper mapper = null;

    @Before
    public void setUp()
    {
        mapper = new RecordingMapper();
        mapper.setUseCache(true);
        mapper.setCacheSize(10);
        mapper.init();
    }

    @Test
    public void testCanonicalNameIsPassedToDoMapping()
    {
        assertEquals("mapped:secure,Admin.vm", mapper.getMappedName("secure,Admin.vm"));
    }

    @Test
    public void testIllegalNameIsRejected()
    {
        assertNull(mapper.getMappedName("..,layouts,Default.vm"));
        assertNull(mapper.getMappedName("a,,b.vm"));
        assertNull(mapper.getMappedName(","));
        assertNull(mapper.getMappedName("a b.vm"));
        assertNull(mapper.getMappedName("secure/Admin.vm"));
        assertNull(mapper.getMappedName("./secure,Admin.vm"));
        assertEquals("doMapping must not be called for an illegal name", 0, mapper.calls);
    }

    @Test
    public void testEmptyNameIsRejectedWithoutWarning()
    {
        assertNull(mapper.getMappedName(null));
        assertNull(mapper.getMappedName(""));
        assertEquals(0, mapper.calls);
    }

    @Test
    public void testNullResultIsNotCached()
    {
        BaseMapper alwaysNull = new BaseMapper()
        {
            @Override
            public String doMapping(String template)
            {
                return null;
            }
        };
        alwaysNull.setUseCache(true);
        alwaysNull.init();

        assertNull(alwaysNull.getMappedName("secure,Admin.vm"));
        assertNull(alwaysNull.getMappedName("secure,Admin.vm"));
        assertEquals(0, alwaysNull.getCacheEntryCount());
    }

    @Test
    public void testIllegalNamesAreNotCached()
    {
        String expected = mapper.getMappedName("secure,Admin.vm");

        assertEquals(1, mapper.getCacheEntryCount());
        assertEquals(expected, mapper.getMappedName("secure,Admin.vm"));

        // the slash spellings are illegal input, they neither map nor fill the cache
        assertNull(mapper.getMappedName("secure/Admin.vm"));
        assertNull(mapper.getMappedName("./secure/Admin.vm"));
        assertNull(mapper.getMappedName("secure//Admin.vm"));
        assertNull(mapper.getMappedName("/secure/Admin.vm"));

        assertEquals("illegal names must not add a cache entry", 1,
                mapper.getCacheEntryCount());
        assertEquals("doMapping must not be called for an illegal name", 1, mapper.calls);

        mapper.getMappedName("other,Page.vm");
        assertEquals(2, mapper.getCacheEntryCount());
    }
}
