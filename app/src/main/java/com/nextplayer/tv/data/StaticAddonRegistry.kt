package com.nextplayer.tv.data

import com.nextplayer.tv.core.AddonEndpoint
import com.nextplayer.tv.core.AddonRegistry

class StaticAddonRegistry(
    latinobirdUrl: String,
    addonLatamUrl: String,
    umbraUrl: String
) : AddonRegistry {

    private val addons = listOf(
        AddonEndpoint(id = "latinobird", name = "Latinobird", baseUrl = latinobirdUrl.trimEnd('/')),
        AddonEndpoint(id = "addon_latam", name = "Addon LATAM", baseUrl = addonLatamUrl.trimEnd('/')),
        AddonEndpoint(id = "umbra", name = "Umbra", baseUrl = umbraUrl.trimEnd('/'))
    ).filter { it.baseUrl.isNotBlank() }

    override fun getAllAddons(): List<AddonEndpoint> = addons
}
