/*
 * Mod Template
 * Copyright (C) 2026 RethinkQAQ
 *
 * This file is part of Mod Template.
 *
 * Mod Template is free software: you can redistribute it and/or modify it under
 * the terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, version 3 of the License.
 *
 * Mod Template is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Lesser General Public License along
 * with Mod Template. If not, see <https://www.gnu.org/licenses/>.
 */

package com.rethinkqaq.modtemplate;

import net.minecraft.resources.ResourceLocation;

public final class LocationCompat {
    public static ResourceLocation create(String path) {
        //? if >=1.21 {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path);
        //?} else {
        /*return new ResourceLocation(Constants.MOD_ID, path);*/
        //?}
    }

    private LocationCompat() {
    }
}
