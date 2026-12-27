package com.example.core

object BrazilMasks {
    fun digitsOnly(raw: String, maxLen: Int): String = raw.filter { it.isDigit() }.take(maxLen)

    fun maskCpf(raw: String): String {
        val d = digitsOnly(raw, 11)
        val sb = StringBuilder()
        d.forEachIndexed { idx, c ->
            if (idx == 3 || idx == 6) sb.append('.')
            if (idx == 9) sb.append('-')
            sb.append(c)
        }
        return sb.toString()
    }

    fun maskCnpj(raw: String): String {
        val d = digitsOnly(raw, 14)
        val sb = StringBuilder()
        d.forEachIndexed { idx, c ->
            if (idx == 2 || idx == 5) sb.append('.')
            if (idx == 8) sb.append('/')
            if (idx == 12) sb.append('-')
            sb.append(c)
        }
        return sb.toString()
    }

    fun maskCpfOrCnpj(raw: String): String {
        val d = digitsOnly(raw, 14)
        return if (d.length <= 11) maskCpf(d) else maskCnpj(d)
    }

    fun maskCep(raw: String): String {
        val d = digitsOnly(raw, 8)
        return if (d.length > 5) "${d.substring(0, 5)}-${d.substring(5)}" else d
    }

    fun maskPhone(raw: String): String {
        val d = digitsOnly(raw, 11)
        return when {
            d.isEmpty() -> ""
            d.length <= 2 -> "(${d}"
            d.length <= 6 -> "(${d.substring(0, 2)}) ${d.substring(2)}"
            d.length <= 10 -> "(${d.substring(0, 2)}) ${d.substring(2, 6)}-${d.substring(6)}"
            else -> "(${d.substring(0, 2)}) ${d.substring(2, 7)}-${d.substring(7)}"
        }
    }

    fun maskDate(raw: String): String {
        val d = digitsOnly(raw, 8)
        val sb = StringBuilder()
        d.forEachIndexed { idx, c ->
            if (idx == 2 || idx == 4) sb.append('/')
            sb.append(c)
        }
        return sb.toString()
    }
}
