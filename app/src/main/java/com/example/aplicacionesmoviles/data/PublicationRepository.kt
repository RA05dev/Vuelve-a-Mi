package com.example.aplicacionesmoviles.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

// The database remains the source of truth for both catalogs.
data class PublicationOption(val id: String, val name: String) { override fun toString() = name }
data class PublicationCatalogs(val categories: List<PublicationOption>, val stations: List<PublicationOption>, val mapStations: List<SearchStation> = emptyList())
data class PublicationInput(val id: String, val type: String, val title: String, val description: String, val categoryId: String, val stationId: Int, val date: String)
data class PublicationRecord(val id: String, val title: String, val description: String, val station: String, val type: String, val createdAt: String, val photoPath: String)

class PublicationRepository(private val client: SupabaseClient = SupabaseClient()) {
    suspend fun catalogs(): PublicationCatalogs {
        fun options(raw: String) = JSONArray(raw).let { rows -> (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index); PublicationOption(row.get("id").toString(), row.getString("nombre"))
        } }
        val stationRows = JSONArray(client.json("GET", "/rest/v1/estaciones?select=id,nombre,latitud,longitud&order=orden"))
        val mapStations = (0 until stationRows.length()).map { index ->
            val row = stationRows.getJSONObject(index)
            SearchStation(row.get("id").toString(), row.getString("nombre"),
                if (row.isNull("latitud")) null else row.getDouble("latitud"),
                if (row.isNull("longitud")) null else row.getDouble("longitud"))
        }
        return PublicationCatalogs(
            options(client.json("GET", "/rest/v1/categorias?activo=eq.true&select=id,nombre&order=nombre")),
            mapStations.map { PublicationOption(it.id, it.name) }, mapStations,
        )
    }

    /** Reuse one client-generated UUID across retries: an interrupted upload never creates a second post. */
    suspend fun publish(input: PublicationInput, jpeg: ByteArray) {
        val uid = client.uid
        val filter = "/rest/v1/publicaciones?id=eq.${input.id}&autor_uid=eq.${URLEncoder.encode(uid, "UTF-8")}"
        var existing = JSONArray(client.json("GET", "$filter&select=id,estado"))
        if (existing.length() > 0 && existing.getJSONObject(0).getString("estado") == "ACTIVA") return
        val fields = JSONObject().put("titulo", input.title).put("descripcion", input.description)
            .put("categoria_id", input.categoryId).put("estacion_id", input.stationId).put("fecha_suceso", input.date)
        if (existing.length() == 0) {
            val create = JSONObject(fields.toString()).put("id", input.id).put("autor_uid", uid).put("tipo", input.type)
            try { client.json("POST", "/rest/v1/publicaciones", create) }
            catch (e: SupabaseException) {
                if (e.status != 409) throw e
                existing = JSONArray(client.json("GET", "$filter&select=id,estado"))
                check(existing.length() == 1)
                if (existing.getJSONObject(0).getString("estado") == "ACTIVA") return
            }
        }
        check(client.uid == uid)
        client.json("PATCH", filter + "&estado=eq.BORRADOR", fields)
        require(jpeg.size <= 5 * 1024 * 1024)
        client.request("POST", "/storage/v1/object/publicaciones/$uid/${input.id}/foto.jpg", jpeg, "image/jpeg", upsert = true)
        check(client.uid == uid)
        client.json("PATCH", filter + "&estado=eq.BORRADOR", JSONObject().put("estado", "ACTIVA"))
        val confirmed = JSONArray(client.json("GET", "$filter&select=id,estado"))
        check(confirmed.length() == 1 && confirmed.getJSONObject(0).getString("estado") == "ACTIVA")
    }

    /** Inicio shows the most recent 100 posts; Buscar and Reportes use paged server queries. */
    suspend fun recent(): List<PublicationRecord> {
        val rows = JSONArray(client.json("GET", "/rest/v1/publicaciones?estado=eq.ACTIVA&select=id,titulo,descripcion,tipo,created_at,foto_path,estaciones(nombre)&order=created_at.desc&limit=100"))
        return (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            PublicationRecord(row.getString("id"), row.getString("titulo"), row.getString("descripcion"),
                row.getJSONObject("estaciones").getString("nombre"), row.getString("tipo"), row.getString("created_at"), row.getString("foto_path"))
        }
    }
    suspend fun photo(path: String): ByteArray {
        require(Regex("""[A-Za-z0-9_-]{1,128}/[0-9a-f-]{36}/foto\.jpg""").matches(path))
        val encoded = path.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        return client.request("GET", "/storage/v1/object/authenticated/publicaciones/$encoded")
    }
}
