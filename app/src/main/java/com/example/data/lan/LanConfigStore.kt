package com.example.data.lan

import com.example.data.model.LanProtocol
import com.example.data.model.LanServerConfig
import com.example.data.security.KeystoreVault
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists LAN server configurations and credentials securely in Android KeystoreVault.
 */
class LanConfigStore(private val vault: KeystoreVault) {

    fun loadServers(): List<LanServerConfig> {
        val raw = vault.getSecret(KeystoreVault.KEY_LAN_SERVERS_JSON) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val proto = LanProtocol.entries.firstOrNull { it.name == o.optString("protocol") }
                        ?: LanProtocol.SMB
                    add(
                        LanServerConfig(
                            id = o.getString("id"),
                            name = o.optString("name", "LAN Server"),
                            protocol = proto,
                            hostOrUrl = o.optString("hostOrUrl"),
                            shareName = o.optString("shareName"),
                            domain = o.optString("domain"),
                            username = o.optString("username"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveServer(config: LanServerConfig, password: String) {
        val current = loadServers().filterNot { it.id == config.id }.toMutableList()
        current.add(config)
        persistList(current)
        if (password.isNotEmpty()) {
            vault.putSecret(KeystoreVault.lanPasswordKey(config.id), password)
        }
    }

    fun getPassword(serverId: String): String =
        vault.getSecret(KeystoreVault.lanPasswordKey(serverId)).orEmpty()

    fun deleteServer(serverId: String) {
        val current = loadServers().filterNot { it.id == serverId }
        persistList(current)
        vault.removeSecret(KeystoreVault.lanPasswordKey(serverId))
    }

    private fun persistList(servers: List<LanServerConfig>) {
        val arr = JSONArray()
        servers.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("protocol", s.protocol.name)
                    .put("hostOrUrl", s.hostOrUrl)
                    .put("shareName", s.shareName)
                    .put("domain", s.domain)
                    .put("username", s.username)
            )
        }
        vault.putSecret(KeystoreVault.KEY_LAN_SERVERS_JSON, arr.toString())
    }
}
