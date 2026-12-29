package com.saerling.moody.module.navidrome

import com.saerling.moody.module.AccountState
import com.saerling.moody.module.HttpRequest
import com.saerling.moody.module.HttpResponse
import com.saerling.moody.module.ModuleHost
import com.saerling.moody.module.ModuleStorage
import com.saerling.moody.module.ResolveResult
import com.saerling.moody.module.TrackQuery
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class NavidromeModuleTest {

    private class FakeHost(val routes: (HttpRequest) -> HttpResponse) : ModuleHost {
        val requests = ArrayList<HttpRequest>()
        override val storage = object : ModuleStorage {
            override fun get(key: String): String? = null
            override fun set(key: String, value: String?) = Unit
        }
        override fun http(request: HttpRequest): HttpResponse {
            requests += request
            return routes(request)
        }
        override fun log(message: String) = Unit
        override val folder: File get() = error("unused")
    }

    private val login = mapOf("server" to "https://casa.example:8443/app/#/login", "user" to "ana b", "password" to "clave larga")

    private fun module(routes: (HttpRequest) -> HttpResponse): Pair<NavidromeModule, FakeHost> {
        val host = FakeHost(routes)
        return NavidromeModule().also { it.attach(host); it.onFields(login) } to host
    }

    private fun ok(inside: String = "") = HttpResponse(200, """{"subsonic-response":{"status":"ok","version":"1.16.1"$inside}}""".toByteArray())

    private fun failed(code: Int) = HttpResponse(200, """{"subsonic-response":{"status":"failed","error":{"code":$code,"message":"no"}}}""".toByteArray())

    private fun song(id: String, title: String = "Lamento Boliviano", suffix: String = "flac", bitRate: Int = 900) =
        """{"id":"$id","title":"$title","artist":"Enanitos Verdes","artists":[{"id":"a","name":"Enanitos Verdes"}],"album":"Big Bang","displayAlbumArtist":"Enanitos Verdes","duration":222,"year":1994,"track":1,"discNumber":1,"coverArt":"al-1","suffix":"$suffix","contentType":"audio/$suffix","bitRate":$bitRate,"samplingRate":44100}"""

    private fun songs(vararg list: String) = ok(""","searchResult3":{"song":[${list.joinToString(",")}]}""")

    private val lamento = TrackQuery("Lamento Boliviano", listOf("Enanitos Verdes"), durationMs = 222_000)

    private fun HttpRequest.param(name: String) = Regex("[?&]$name=([^&]*)").find(url)?.groupValues?.get(1)

    @Test
    fun `sends a salted hash and never the password`() = runBlocking {
        val (navidrome, host) = module { ok() }
        assertEquals(AccountState.SignedIn("ana b"), navidrome.verifyAccount())
        val request = host.requests.single()
        assertTrue(request.url.startsWith("https://casa.example:8443/rest/ping.view?u=ana%20b&"))
        val expected = MessageDigest.getInstance("MD5").digest(("clave larga" + request.param("s")).toByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals(expected, request.param("t"))
        assertFalse("clave" in request.url)
    }

    @Test
    fun `signed out until all three are typed`() = runBlocking {
        val (navidrome, host) = module { ok() }
        navidrome.onFields(login - "password")
        assertEquals(AccountState.SignedOut, navidrome.verifyAccount())
        assertTrue(host.requests.isEmpty())
    }

    @Test
    fun `a wrong password holds until it's changed`() = runBlocking {
        val (navidrome, _) = module { failed(40) }
        assertEquals(AccountState.Expired("Usuario o contraseña incorrectos"), navidrome.verifyAccount())
        navidrome.onFields(login + ("password" to "otra"))
        assertEquals(AccountState.SignedIn("ana b"), navidrome.accountState())
    }

    @Test
    fun `a page that isn't a server says so`() = runBlocking {
        val (navidrome, _) = module { HttpResponse(200, "<html>".toByteArray()) }
        assertEquals(AccountState.Expired("Esa dirección no es de un servidor Navidrome"), navidrome.verifyAccount())
    }

    @Test
    fun `reads addresses the way people type them`() {
        val navidrome = NavidromeModule()
        assertEquals("https://casa.ts.net:8443", navidrome.baseOf(" casa.ts.net:8443/ "))
        assertEquals("http://192.168.10.14:4533", navidrome.baseOf("192.168.10.14:4533"))
        assertEquals("http://homedroid:4533", navidrome.baseOf("homedroid:4533/app"))
        assertEquals("https://casa.example/musica", navidrome.baseOf("https://casa.example/musica/"))
        assertNull(navidrome.baseOf("ftp://casa.example"))
        assertNull(navidrome.baseOf("  "))
    }

    @Test
    fun `plays the file as it is`() = runBlocking {
        val (navidrome, _) = module { songs(song("1")) }
        val stream = (navidrome.resolve(lamento, emptyMap()) as ResolveResult.Found).stream
        assertTrue("/rest/stream.view?" in stream.url && "&id=1&format=raw" in stream.url)
        assertEquals("FLAC", stream.codec)
        assertEquals("FLAC 900", stream.qualityLabel)
        assertEquals(44_100, stream.sampleRateHz)
    }

    @Test
    fun `asks for a lighter stream only when the file is heavier`() = runBlocking {
        val light = mapOf("quality" to "high")
        val heavy = module { songs(song("1")) }.first.resolve(lamento, light) as ResolveResult.Found
        assertTrue("&format=mp3&maxBitRate=320" in heavy.stream.url)
        assertNull(heavy.stream.sampleRateHz)
        val small = module { songs(song("1", suffix = "mp3", bitRate = 192)) }.first.resolve(lamento, light) as ResolveResult.Found
        assertTrue("&format=raw" in small.stream.url)
    }

    @Test
    fun `a song that isn't there is asked for once`() = runBlocking {
        val (navidrome, host) = module { songs(song("1", title = "Otra cosa")) }
        assertTrue(navidrome.resolve(lamento, emptyMap()) is ResolveResult.NotFound)
        val asked = host.requests.size
        assertTrue(navidrome.resolve(lamento, emptyMap()) is ResolveResult.NotFound)
        assertEquals(asked, host.requests.size)
    }

    @Test
    fun `lists the whole library page by page`() = runBlocking {
        val total = 1_200
        val (navidrome, _) = module { request ->
            val from = request.param("songOffset")!!.toInt()
            val upTo = minOf(from + request.param("songCount")!!.toInt(), total)
            songs(*(from until upTo).map { song("$it") }.toTypedArray())
        }
        val ids = ArrayList<String>()
        navidrome.library { page -> ids += page.map { it.id } }
        assertEquals((0 until total).map { "$it" }, ids)
    }

    @Test
    fun `a list cut short throws instead of ending`() = runBlocking {
        val (navidrome, _) = module { request ->
            if (request.param("songOffset") == "0") songs(*(0 until 500).map { song("$it") }.toTypedArray()) else throw IOException("https://casa.example?t=secreto")
        }
        try {
            navidrome.library {}
            fail("should have thrown")
        } catch (e: Exception) {
            assertFalse("secreto" in e.message.orEmpty())
        }
    }

    @Test
    fun `opens a song by its id and says when it's gone`() = runBlocking {
        val (navidrome, _) = module { request -> if (request.param("id") == "1") ok(""","song":${song("1")}""") else failed(70) }
        assertTrue(navidrome.open("1", emptyMap()) is ResolveResult.Found)
        assertTrue(navidrome.open("2", emptyMap()) is ResolveResult.NotFound)
        // a missing song isn't trouble with the account
        assertEquals(AccountState.SignedIn("ana b"), navidrome.accountState())
    }

    @Test
    fun `a missing cover isn't kept as a picture`() {
        val (navidrome, _) = module { request ->
            if (request.param("id") == "al-1") HttpResponse(200, ByteArray(3), mapOf("content-type" to "image/jpeg")) else failed(70)
        }
        assertEquals(3, navidrome.cover("al-1")!!.size)
        assertNull(navidrome.cover("al-2"))
    }
}
