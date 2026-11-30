package com.example.aplicacionesmoviles.data

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLEncoder
import java.util.UUID

data class Conversation(
    val id: String,
    val publicationId: String,
    val title: String,
    val status: String,
    val author: String,
    val activity: String,
    val lastText: String,
    val blocked: Boolean = false,
    val blockedByMe: Boolean = false,
    val otherName: String = "",
    val type: String = "",
)
data class InformativeMessage(val id: String, val sender: String, val text: String, val createdAt: String)
class MessagingRepository(private val client: SupabaseClient = SupabaseClient()) {
    private fun uuid(id: String) = UUID.fromString(id).toString()
    private fun encode(text: String) = URLEncoder.encode(text,"UTF-8").replace("+","%20")
    private fun optName(r: JSONObject, vararg keys: String): String =
        keys.firstNotNullOfOrNull { key ->
            if (!r.has(key) || r.isNull(key)) null else r.optString(key).trim().takeIf { it.isNotEmpty() }
        }.orEmpty()
    private fun conversation(r: JSONObject): Conversation {
        val authorUid = r.getString("autor_uid")
        val currentUid = runCatching { client.uid }.getOrNull()
        val participantName = optName(r, "otro_nombre", "participante_nombre").ifEmpty {
            if (currentUid != null && authorUid == currentUid) optName(r, "consultor_nombre")
            else optName(r, "autor_nombre")
        }
        return Conversation(
            r.getString("id"),
            r.getString("publicacion_id"),
            r.getString("titulo"),
            r.getString("estado"),
            authorUid,
            r.getString("ultima_actividad"),
            if (r.isNull("ultimo_texto")) "" else r.getString("ultimo_texto"),
            r.optBoolean("bloqueada"),
            r.optBoolean("bloqueada_por_mi"),
            participantName,
            optName(r, "tipo"),
        )
    }
    suspend fun inbox(after: Conversation? = null): List<Conversation> {
        val body = JSONObject().put("p_despues_fecha",after?.activity ?: JSONObject.NULL).put("p_despues_id",after?.id ?: JSONObject.NULL)
        val rows = JSONArray(client.json("POST","/rest/v1/rpc/listar_conversaciones",body))
        return (0 until rows.length()).map { conversation(rows.getJSONObject(it)) }
    }
    suspend fun header(id: String): Conversation {
        val rows = JSONArray(client.json("POST","/rest/v1/rpc/consultar_conversacion",JSONObject().put("p_id",uuid(id))))
        if (rows.length() != 1) throw SupabaseException(404)
        return conversation(rows.getJSONObject(0))
    }
    suspend fun open(publication: String): String = uuid(JSONTokener(client.json("POST","/rest/v1/rpc/abrir_conversacion",JSONObject().put("p_publicacion",uuid(publication)))).nextValue().toString())
    suspend fun messages(id: String, after: InformativeMessage? = null, before: InformativeMessage? = null): List<InformativeMessage> {
        require(after == null || before == null)
        val cursor = after ?: before
        val operator = if (after != null) "gt" else "lt"
        val filter = cursor?.let { "&or=(created_at.$operator.${encode(it.createdAt)},and(created_at.eq.${encode(it.createdAt)},id.$operator.${uuid(it.id)}))" }.orEmpty()
        val order = if (after != null) "asc" else "desc"
        val rows = JSONArray(client.json("GET","/rest/v1/mensajes?conversacion_id=eq.${uuid(id)}&select=id,emisor_uid,created_at,texto&order=created_at.$order,id.$order&limit=50$filter"))
        val items = (0 until rows.length()).map { rows.getJSONObject(it).let { r ->
            InformativeMessage(r.getString("id"),r.getString("emisor_uid"),r.getString("texto"),r.getString("created_at"))
        } }
        return if (after == null) items.reversed() else items
    }
    suspend fun block(conversation: String,blocked: Boolean) {
        val response = client.json("POST","/rest/v1/rpc/bloquear_conversacion",JSONObject().put("p_conversacion",uuid(conversation)).put("p_bloquear",blocked))
        check(JSONTokener(response).nextValue() == blocked)
    }
    suspend fun report(conversation: String,reason: String) {
        uuid(JSONTokener(client.json("POST","/rest/v1/rpc/reportar_conversacion",JSONObject().put("p_conversacion",uuid(conversation)).put("p_motivo",reason))).nextValue().toString())
    }
    suspend fun send(conversation: String,id: String,text: String) {
        val response = client.json("POST","/rest/v1/rpc/enviar_texto",JSONObject().put("p_conversacion",uuid(conversation)).put("p_id",uuid(id)).put("p_texto",text))
        check(uuid(JSONTokener(response).nextValue().toString()) == uuid(id))
    }
}
