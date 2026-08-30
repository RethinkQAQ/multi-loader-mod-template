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

import com.rethinkqaq.modtemplate.platform.services.IPlatformHelper;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;

public class NeoForgePlatFormHelper implements IPlatformHelper {
    @Override
    public String getPlatformName() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        //? >= 1.21.10 {
        /*return !FMLLoader.getCurrent().isProduction();
        *///?} else {
        return !FMLLoader.isProduction();
        //?}

    }
}
