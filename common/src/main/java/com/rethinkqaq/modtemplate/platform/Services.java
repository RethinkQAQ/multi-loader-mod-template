/*
 * Mod Template
 * Copyright (C) 2026 RethinkQAQ
 *
 * This file is part of Mod Template.
 *
 * Mod Template is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, version 3 of the License.
 *
 * Mod Template is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Lesser General Public License along
 * with Mod Template. If not, see <https://www.gnu.org/licenses/>.
 */
package com.rethinkqaq.modtemplate.platform;

import com.rethinkqaq.modtemplate.Constants;
import com.rethinkqaq.modtemplate.platform.services.IPlatformHelper;

import java.util.Iterator;
import java.util.ServiceLoader;

// Service loaders are a built-in Java feature that allow us to locate implementations of an interface that vary from one
// environment to another. In the context of MultiLoader we use this feature to access a mock API in the common code that
// is swapped out for the platform specific implementation at runtime.
public class Services {

    // In this example we provide a platform helper which provides information about what platform the mod is running on.
    // For example this can be used to check if the code is running on Forge vs Fabric, or to ask the modloader if another
    // mod is loaded.
    public static final IPlatformHelper PLATFORM = load(IPlatformHelper.class);

    // This code is used to load a service for the current environment. Your implementation of the service must be defined
    // manually by including a text file in META-INF/services named with the fully qualified class name of the service.
    // Inside the file you should write the fully qualified class name of the implementation to load for the platform. For
    // example our file on Forge points to ForgePlatformHelper while Fabric points to FabricPlatformHelper.
    public static <T> T load(Class<T> clazz) {

        ServiceLoader<T> loader = ServiceLoader.load(clazz, Services.class.getClassLoader());

        Iterator<T> iterator = loader.iterator();
        if (iterator.hasNext()) {
            throw new IllegalStateException("Failed to load service " + clazz.getName());
        }
        T loadedService = iterator.next();

        Constants.LOG.debug("Loaded {} for service {}", loadedService, clazz);
        return loadedService;
    }
}
