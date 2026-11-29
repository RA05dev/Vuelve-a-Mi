package com.example.aplicacionesmoviles.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ReportItem(val id: String, val title: String, val description: String, val type: String,
    val status: String, val date: String, val createdAt: String, val photoPath: String, val station: String, val category: String, val reviewDates: Boolean = false)
data class ReportsPage(val items: List<ReportItem>, val total: Long)
data class ReportDetail(val id: String, val author: String, val title: String, val description: String,
    val type: String, val status: String, val date: String, val revision: String, val photoPath: String,
    val stationId: String, val station: String, val categoryId: String, val category: String,
    val recoveredAt: String? = null, val createdAt: String? = null)

class ReportsRepository(private val client: SupabaseClient = SupabaseClient()) {
    suspend fun page(scope: String, status: String, type: String, after: ReportItem? = null): ReportsPage {
        val body = JSONObject().put("p_ambito",scope).put("p_estado",status).put("p_tipo",type).put("p_limite", 30)
            .put("p_despues_fecha", after?.createdAt ?: JSONObject.NULL).put("p_despues_id", after?.id ?: JSONObject.NULL)
        val rows = JSONArray(client.json("POST", "/rest/v1/rpc/listar_reportes_filtrados", body))
        return ReportsPage((0 until rows.length()).map { rows.getJSONObject(it).let { r ->
            ReportItem(r.getString("id"),r.getString("titulo"),r.getString("descripcion"),r.getString("tipo"),
                r.getString("estado"),r.getString("fecha_suceso"),r.getString("created_at"),r.getString("foto_path"),
                r.getString("estacion_nombre"),r.getString("categoria_nombre"))
        } }, if (rows.length() == 0) 0 else rows.getJSONObject(0).getLong("total"))
    }
    suspend fun matches(source: ReportDetail): ReportsPage {
        val rows = JSONArray(client.json("POST", "/rest/v1/rpc/coincidencias_publicacion",
            JSONObject().put("p_id", UUID.fromString(source.id).toString())))
        return ReportsPage((0 until rows.length()).map { rows.getJSONObject(it).let { r ->
            ReportItem(r.getString("id"),r.getString("titulo"),r.getString("descripcion"),r.getString("tipo"),
                r.getString("estado"),r.getString("fecha_suceso"),r.getString("created_at"),r.getString("foto_path"),
                r.getString("estacion_nombre"),r.getString("categoria_nombre"),
                MatchRules.reviewDates(source.type,source.date,r.getString("fecha_suceso")))
        } }, if (rows.length() == 0) 0 else rows.getJSONObject(0).getLong("total"))
    }
    suspend fun detail(id: String): ReportDetail {
        val safeId = UUID.fromString(id).toString()
        val rows = JSONArray(client.json("GET", "/rest/v1/publicaciones?id=eq.$safeId&select=id,autor_uid,titulo,descripcion,tipo,estado,fecha_suceso,created_at,updated_at,recuperada_at,foto_path,estacion_id,categoria_id,estaciones(nombre),categorias(nombre)"))
        if (rows.length() != 1) throw SupabaseException(404)
        val r = rows.getJSONObject(0)
        return ReportDetail(r.getString("id"),r.getString("autor_uid"),r.getString("titulo"),r.getString("descripcion"),
            r.getString("tipo"),r.getString("estado"),r.getString("fecha_suceso"),r.getString("updated_at"),r.getString("foto_path"),
            r.get("estacion_id").toString(),r.getJSONObject("estaciones").getString("nombre"),r.getString("categoria_id"),r.getJSONObject("categorias").getString("nombre"),
            if (r.isNull("recuperada_at")) null else r.getString("recuperada_at"),
            if (r.isNull("created_at")) null else r.getString("created_at"))
    }
    suspend fun edit(id: String, revision: String, title: String, description: String, category: String, station: String, date: String) {
        val rows = JSONArray(client.json("POST", "/rest/v1/rpc/editar_publicacion", JSONObject()
            .put("p_id", UUID.fromString(id).toString()).put("p_revision",revision).put("p_titulo",title.trim())
            .put("p_descripcion",description.trim()).put("p_categoria",category).put("p_estacion",station.toInt()).put("p_fecha",date)))
        check(rows.length() == 1)
    }
    suspend fun recover(item: ReportDetail): ReportDetail {
        val rows = JSONArray(client.json("POST", "/rest/v1/rpc/recuperar_publicacion", JSONObject().put("p_id",item.id).put("p_revision",item.revision)))
        check(rows.length() == 1 && rows.getJSONObject(0).getString("estado") == "RECUPERADA")
        return detail(item.id)
    }
    suspend fun withdraw(item: ReportDetail) {
        val rows = JSONArray(client.json("POST", "/rest/v1/rpc/retirar_publicacion", JSONObject().put("p_id",item.id).put("p_revision",item.revision)))
        check(rows.length() == 1 && rows.getJSONObject(0).getString("estado") == "RETIRADA")
    }
}
