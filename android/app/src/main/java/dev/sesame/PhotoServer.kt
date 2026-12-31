package dev.sesame

class PhotoServer private constructor(val origin: String) {
    fun imageUrl(path: String): String {
        require(imagePath.matches(path)) { "Unexpected photo path" }
        return origin + path
    }

    companion object {
        const val EMULATOR = "http://10.0.2.2:8787"
        private val address = Regex("""(?:http://)?([0-9]{1,3}(?:\.[0-9]{1,3}){3})(?::([0-9]{1,5}))?/?""")
        private val imagePath = Regex("""/photos/(?:thumbs/)?[a-z0-9-]+\.jpg""")

        fun parse(input: String): PhotoServer? {
            val (host, rawPort) = address.matchEntire(input.trim())?.destructured ?: return null
            val octets = host.split('.').map { it.toInt() }
            if (octets.any { it > 255 } || octets.joinToString(".") != host) return null
            val local = octets[0] == 10 || (octets[0] == 172 && octets[1] in 16..31) ||
                (octets[0] == 192 && octets[1] == 168) || host == "127.0.0.1"
            val port = rawPort.toIntOrNull() ?: 8787
            if (!local || port !in 1..65535) return null
            return PhotoServer("http://$host:$port")
        }
    }
}
