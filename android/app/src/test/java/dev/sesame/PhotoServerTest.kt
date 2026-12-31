package dev.sesame

import org.junit.Assert.*
import org.junit.Test

class PhotoServerTest {
    @Test fun acceptsEmulatorAndPrivateAddresses() {
        assertEquals(PhotoServer.EMULATOR, PhotoServer.parse("10.0.2.2")?.origin)
        assertEquals("http://192.168.1.20:9090", PhotoServer.parse(" http://192.168.1.20:9090/ ")?.origin)
        for (ip in listOf("10.1.2.3", "172.16.0.1", "172.31.255.1", "127.0.0.1")) {
            assertEquals("http://$ip:8787", PhotoServer.parse(ip)?.origin)
        }
    }

    @Test fun rejectsNonLocalAndMalformedAddresses() {
        for (input in listOf("8.8.8.8", "172.15.0.1", "172.32.0.1", "10.0.0.256", "010.0.0.1",
            "10.0.0.1:0", "10.0.0.1:65536", "10.0.0.1@host", "host", "10.0.0.1/api/photos")) {
            assertNull(input, PhotoServer.parse(input))
        }
    }

    @Test fun keepsPhotosAndThumbnailsOnTheSelectedServer() {
        val server = PhotoServer.parse("192.168.1.20:9000")!!
        for (path in listOf("/photos/shore-1.jpg", "/photos/thumbs/shore-1.jpg")) {
            assertEquals("http://192.168.1.20:9000$path", server.imageUrl(path))
        }
        for (path in listOf("//host/photo.jpg", "/photos/../app.js", "http://host/photo.jpg")) {
            assertThrows(IllegalArgumentException::class.java) { server.imageUrl(path) }
        }
    }
}
