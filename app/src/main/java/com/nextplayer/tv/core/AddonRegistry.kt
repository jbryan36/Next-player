package com.nextplayer.tv.core

data class AddonEndpoint(
    val id: String,
    val name: String,
    val baseUrl: String
)

interface AddonRegistry {
    fun getAllAddons(): List<AddonEndpoint>
    fun getPrimaryAddon(): AddonEndpoint? = getAllAddons().firstOrNull()
}
