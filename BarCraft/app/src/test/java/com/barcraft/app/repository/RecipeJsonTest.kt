package com.barcraft.app.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Importar recetas desde JSON (#75). org.json necesita Robolectric en las pruebas. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RecipeJsonTest {

    private val exported = """
        [
          {
            "nombre": "Mojito",
            "descripcion": "Fresco",
            "categoria": "Clásico",
            "dificultad": 2,
            "tiempoMin": 5,
            "humo": false,
            "garnish": true,
            "descripcionGarnish": "Hierbabuena",
            "imagen": "/data/user/0/com.barcraft.app/files/foto.jpg",
            "ingredientes": [
              {"nombre": "Ron", "cantidad": "50 ml", "tipo": "Alcohol"},
              {"nombre": "Lima", "cantidad": "1", "tipo": "Fruta"}
            ],
            "pasos": ["Machacar", "", "Servir"],
            "valoraciones": [{"votante": "Ana", "estrellas": 9, "comentario": "Rico"}]
          }
        ]
    """.trimIndent()

    @Test
    fun leeLoQueExportaLaApp() {
        val list = RecipeJson.parse(exported)
        assertEquals(1, list.size)
        val r = list.first()
        assertEquals("Mojito", r.draft.name)
        assertEquals(2, r.draft.ingredients.size)
        assertEquals(listOf("Machacar", "Servir"), r.draft.steps)
        // La foto de otro móvil no sirve: se descarta.
        assertEquals("", r.draft.imageUri)
        assertEquals(6, r.ratings.first().stars)
    }

    @Test
    fun mismaRecetaMismaClave() {
        val a = RecipeJson.key("Mojito", listOf("Ron", "Lima"))
        val b = RecipeJson.key(" mojíto ", listOf("lima", "ron"))
        assertEquals(a, b)
    }

    @Test
    fun archivoInvalido() {
        listOf("hola", "{}", "[1, 2]", """[{"descripcion": "sin nombre"}]""").forEach { text ->
            val failed = runCatching { RecipeJson.parse(text) }.exceptionOrNull()
            assertTrue(text, failed is InvalidRecipeFileException)
        }
    }

    @Test
    fun listaVaciaNoEsError() {
        assertTrue(RecipeJson.parse("[]").isEmpty())
    }
}
