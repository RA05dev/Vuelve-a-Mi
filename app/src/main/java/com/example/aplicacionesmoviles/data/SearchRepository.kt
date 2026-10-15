package com.example.aplicacionesmoviles.data

import org.json.JSONArray
import org.json.JSONObject

data class SearchFilters(val text: String = "", val category: String = "", val station: String = "", val type: String = "", val fromDate: String = "") {
    fun body(): JSONObject = JSONObject().put("p_texto", text.trim()).put("p_categoria", category.ifEmpty { null })
        .put("p_estacion", station.toIntOrNull() ?: JSONObject.NULL).put("p_tipo", type.ifEmpty { null })
        .put("p_fecha_desde", fromDate.ifEmpty { null })
}
data class SearchStation(val id: String, val name: String, val latitude: Double?, val longitude: Double?) {
    override fun toString() = name
}
data class SearchCatalogs(val categories: List<PublicationOption>, val stations: List<SearchStation>)
data class SearchItem(val id: String, val title: String, val description: String, val type: String,
    val date: String, val createdAt: String, val photoPath: String, val stationId: String, val station: String, val category: String)
data class SearchPage(val items: List<SearchItem>, val total: Long)
data class SearchMapGroup(val stationId: String, val station: String, val latitude: Double?, val longitude: Double?, val total: Long, val lost: Long, val found: Long)

class SearchRepository(private val client: SupabaseClient = SupabaseClient()) {
    private fun JSONObject.coordinate(key: String): Double? = if (isNull(key)) null else getDouble(key)
    suspend fun catalogs(): SearchCatalogs {
        val categories = JSONArray(client.json("GET", "/rest/v1/categorias?activo=eq.true&select=id,nombre&order=nombre"))
        val stations = JSONArray(client.json("GET", "/rest/v1/estaciones?select=id,nombre,latitud,longitud&order=orden"))
        return SearchCatalogs(
            (0 until categories.length()).map { categories.getJSONObject(it).let { row -> PublicationOption(row.get("id").toString(), row.getString("nombre")) } },
            (0 until stations.length()).map { stations.getJSONObject(it).let { row -> SearchStation(row.get("id").toString(), row.getString("nombre"), row.coordinate("latitud"), row.coordinate("longitud")) } },
        )
    }
    suspend fun page(filters: SearchFilters, after: SearchItem? = null): SearchPage {
        val body = filters.body().put("p_limite", 30).put("p_despues_fecha", after?.createdAt ?: JSONObject.NULL)
            .put("p_despues_id", after?.id ?: JSONObject.NULL)
        val rows = JSONArray(client.json("POST", "/rest/v1/rpc/buscar_publicaciones", body))
        return SearchPage((0 until rows.length()).map { index -> rows.getJSONObject(index).let { row ->
            SearchItem(row.getString("id"), row.getString("titulo"), row.getString("descripcion"), row.getString("tipo"),
                row.getString("fecha_suceso"), row.getString("created_at"), row.getString("foto_path"),
                row.get("estacion_id").toString(), row.getString("estacion_nombre"), row.getString("categoria_nombre"))
        } }, if (rows.length() == 0) 0 else rows.getJSONObject(0).getLong("total"))
    }
    suspend fun map(filters: SearchFilters): List<SearchMapGroup> {
        val rows = JSONArray(client.json("POST", "/rest/v1/rpc/buscar_publicaciones_mapa", filters.body()))
        return (0 until rows.length()).map { rows.getJSONObject(it).let { row ->
            SearchMapGroup(row.get("estacion_id").toString(), row.getString("estacion_nombre"), row.coordinate("latitud"), row.coordinate("longitud"),
                row.getLong("total"), row.getLong("perdidos"), row.getLong("encontrados"))
        } }
    }
}
