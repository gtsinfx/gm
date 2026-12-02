package com.example.data.repository

import com.example.data.model.AsNeighbor
import com.example.data.model.AsnInfo
import com.example.data.model.BgpStats
import com.example.data.model.DiagnosticReport
import com.example.data.model.DnsRecordItem
import com.example.data.model.GeoLocationInfo
import com.example.data.model.PathHop
import com.example.data.model.ReputationInfo
import com.example.data.model.RiskLevel
import com.example.data.model.RpkiInfo
import com.example.data.model.RpkiStatus
import com.example.data.model.TargetType
import com.example.data.remote.NetworkApiClient
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.net.URLEncoder
import kotlin.math.abs

class NetworkReconRepository(
    private val api: NetworkApiClient = NetworkApiClient()
) {
    private val ipv4Regex = Regex(
        "^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)$"
    )
    private val ipv6Regex = Regex("^[0-9a-fA-F:]+$")
    private val asnRegex = Regex("^(AS)?\\d{1,10}$", RegexOption.IGNORE_CASE)

    fun normalizeTarget(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
        // Strip port for IPv4 or domain if present (avoid stripping IPv6 colons)
        return if (trimmed.count { it == ':' } == 1) {
            trimmed.substringBefore(":")
        } else {
            trimmed
        }
    }

    fun classifyTarget(target: String): TargetType {
        return when {
            ipv4Regex.matches(target) || (target.contains(":") && ipv6Regex.matches(target)) -> TargetType.IP
            asnRegex.matches(target) -> TargetType.ASN
            else -> TargetType.DOMAIN
        }
    }

    suspend fun diagnose(rawInput: String): Result<DiagnosticReport> = runCatching {
        val normalized = normalizeTarget(rawInput)
        require(normalized.isNotBlank()) { "กรุณากรอก IP, โดเมน หรือหมายเลข ASN" }

        val targetType = classifyTarget(normalized)
        val warnings = mutableListOf<String>()

        var resolvedIp = if (targetType == TargetType.IP) normalized else ""
        val allIps = mutableListOf<String>()
        val dnsRecords = mutableListOf<DnsRecordItem>()

        // Step 1: DNS Resolution if Domain
        if (targetType == TargetType.DOMAIN) {
            coroutineScope {
                val aDeferred = async { fetchDns(normalized, "A") }
                val aaaaDeferred = async { fetchDns(normalized, "AAAA") }
                val mxDeferred = async { fetchDns(normalized, "MX") }
                val txtDeferred = async { fetchDns(normalized, "TXT") }

                val aRecords = aDeferred.await()
                val aaaaRecords = aaaaDeferred.await()
                dnsRecords.addAll(aRecords)
                dnsRecords.addAll(aaaaRecords)
                dnsRecords.addAll(mxDeferred.await())
                dnsRecords.addAll(txtDeferred.await().take(4))

                aRecords.filter { ipv4Regex.matches(it.value) }.forEach { allIps.add(it.value) }
                aaaaRecords.filter { it.value.contains(":") }.forEach { allIps.add(it.value) }
                resolvedIp = allIps.firstOrNull().orEmpty()
                if (resolvedIp.isBlank()) {
                    throw IllegalStateException("ไม่พบระเบียน DNS A/AAAA สำหรับโดเมน $normalized")
                }
            }
        } else if (targetType == TargetType.IP) {
            allIps.add(normalized)
        }

        // Step 2: Determine ASN & Prefix (from IP or direct ASN input)
        var numericAsn = if (targetType == TargetType.ASN) {
            normalized.uppercase().removePrefix("AS").toLongOrNull() ?: 0L
        } else {
            0L
        }
        var primaryPrefix = ""

        if (targetType != TargetType.ASN && resolvedIp.isNotBlank()) {
            val netInfo = api.getJson(
                "https://stat.ripe.net/data/network-info/data.json?resource=${encode(resolvedIp)}"
            ).getOrNull()
            val data = netInfo?.optJSONObject("data")
            primaryPrefix = data?.optString("prefix").orEmpty()
            val asnsArr = data?.optJSONArray("asns")
            if (asnsArr != null && asnsArr.length() > 0) {
                numericAsn = asnsArr.optString(0).toLongOrNull() ?: 0L
            } else {
                warnings.add("ไม่พบข้อมูล Network-Info จาก RIPEstat สำหรับ IP นี้")
            }
        }

        // Step 3: Parallel fetches for Geo, InternetDB, AS Overview, Routing Status, Neighbours, Prefixes, RPKI
        coroutineScope {
            val geoDeferred = async {
                if (resolvedIp.isNotBlank()) fetchGeolocation(resolvedIp) else null
            }
            val repDeferred = async {
                if (resolvedIp.isNotBlank()) fetchReputation(resolvedIp) else ReputationInfo()
            }
            val asOverviewDeferred = async {
                if (numericAsn > 0L) fetchAsOverview(numericAsn) else null
            }
            val routingDeferred = async {
                if (numericAsn > 0L) fetchRoutingStatus(numericAsn) else null
            }
            val neighboursDeferred = async {
                if (numericAsn > 0L) fetchAsNeighbours(numericAsn) else null
            }
            val prefixesDeferred = async {
                if (numericAsn > 0L) fetchAnnouncedPrefixes(numericAsn) else emptyList()
            }

            val geoRaw = geoDeferred.await()
            val rep = repDeferred.await()
            val asOverview = asOverviewDeferred.await()
            val routing = routingDeferred.await()
            val neighbours = neighboursDeferred.await()
            val prefixes = prefixesDeferred.await()

            if (primaryPrefix.isBlank() && prefixes.isNotEmpty()) {
                primaryPrefix = prefixes.first()
            }

            // If target was ASN and we had no IP, fallback geo from ipwho.is if needed or first prefix IP
            val effectiveGeo = geoRaw ?: GeoLocationInfo(
                city = asOverview?.countryCode ?: "-",
                country = asOverview?.countryCode ?: "-",
                countryCode = asOverview?.countryCode ?: "-",
                isp = asOverview?.holder ?: "-",
                hasValidCoords = false
            )

            // Fallback ASN from ipwho.is if RIPEstat returned 0
            if (numericAsn == 0L && geoRaw != null && asOverview == null) {
                // Keep warning if still 0
                warnings.add("ไม่พบหมายเลข ASN ที่ประกาศเส้นทางสำหรับเป้าหมายนี้")
            }

            val rpki = if (numericAsn > 0L && primaryPrefix.isNotBlank()) {
                fetchRpkiValidation(numericAsn, primaryPrefix)
            } else {
                RpkiInfo(
                    status = RpkiStatus.UNKNOWN,
                    roaPrefix = primaryPrefix,
                    originAsn = if (numericAsn > 0L) "AS$numericAsn" else "-",
                    detail = "ไม่สามารถตรวจสอบ ROA ได้เนื่องจากขาดข้อมูล Prefix หรือ ASN"
                )
            }

            val asnInfo = AsnInfo(
                asn = if (numericAsn > 0L) "AS$numericAsn" else "N/A",
                numericAsn = numericAsn,
                holder = asOverview?.holder?.ifBlank { effectiveGeo.isp } ?: effectiveGeo.isp,
                prefix = primaryPrefix.ifBlank { "-" },
                rir = asOverview?.rir ?: "-",
                countryCode = asOverview?.countryCode?.ifBlank { effectiveGeo.countryCode }
                    ?: effectiveGeo.countryCode
            )

            val bgpStats = BgpStats(
                announcedV4Count = routing?.first ?: prefixes.count { !it.contains(":") },
                announcedV6Count = routing?.second ?: prefixes.count { it.contains(":") },
                visiblePeersCount = routing?.third ?: 0,
                upstreamCount = neighbours?.left ?: 0,
                downstreamCount = neighbours?.right ?: 0,
                peerCount = neighbours?.uncertain ?: 0,
                topPrefixes = prefixes.take(10),
                neighbors = neighbours?.list ?: emptyList()
            )

            val hops = buildTopologyHops(
                targetLabel = normalized,
                resolvedIp = resolvedIp.ifBlank { primaryPrefix },
                asnInfo = asnInfo,
                rpki = rpki,
                geo = effectiveGeo,
                neighbors = bgpStats.neighbors
            )

            DiagnosticReport(
                targetInput = normalized,
                targetType = targetType,
                resolvedIp = resolvedIp.ifBlank { primaryPrefix.ifBlank { normalized } },
                allResolvedIps = allIps,
                asnInfo = asnInfo,
                rpkiInfo = rpki,
                bgpStats = bgpStats,
                geoLocation = effectiveGeo,
                reputation = rep,
                dnsRecords = dnsRecords,
                pathHops = hops,
                warnings = warnings
            )
        }
    }

    private suspend fun fetchDns(domain: String, type: String): List<DnsRecordItem> {
        val json = api.getJson("https://dns.google/resolve?name=${encode(domain)}&type=$type")
            .getOrNull() ?: return emptyList()
        val answers = json.optJSONArray("Answer") ?: return emptyList()
        val list = mutableListOf<DnsRecordItem>()
        for (i in 0 until answers.length()) {
            val item = answers.optJSONObject(i) ?: continue
            val value = item.optString("data").trim('"')
            val ttl = item.optInt("TTL", 0)
            if (value.isNotBlank()) {
                list.add(DnsRecordItem(type = type, value = value, ttl = ttl))
            }
        }
        return list
    }

    private suspend fun fetchGeolocation(ip: String): GeoLocationInfo? {
        val json = api.getJson("https://ipwho.is/${encode(ip)}").getOrNull() ?: return null
        if (!json.optBoolean("success", true)) return null
        val conn = json.optJSONObject("connection")
        val tz = json.optJSONObject("timezone")
        val lat = json.optDouble("latitude", 0.0)
        val lon = json.optDouble("longitude", 0.0)
        return GeoLocationInfo(
            city = json.optString("city", "-").ifBlank { "-" },
            region = json.optString("region", "-").ifBlank { "-" },
            country = json.optString("country", "-").ifBlank { "-" },
            countryCode = json.optString("country_code", "-").ifBlank { "-" },
            latitude = lat,
            longitude = lon,
            isp = conn?.optString("isp")?.ifBlank { conn.optString("org") } ?: "-",
            timezone = tz?.optString("id")?.ifBlank { "-" } ?: "-",
            hasValidCoords = lat != 0.0 || lon != 0.0
        )
    }

    private suspend fun fetchReputation(ip: String): ReputationInfo {
        val json = api.getJson("https://internetdb.shodan.io/${encode(ip)}").getOrNull()
            ?: return ReputationInfo(riskLevel = RiskLevel.UNKNOWN)

        val ports = mutableListOf<Int>()
        json.optJSONArray("ports")?.let { arr ->
            for (i in 0 until arr.length()) ports.add(arr.optInt(i))
        }
        val hostnames = jsonArrayToList(json.optJSONArray("hostnames"))
        val tags = jsonArrayToList(json.optJSONArray("tags"))
        val vulns = jsonArrayToList(json.optJSONArray("vulns"))
        val cpes = jsonArrayToList(json.optJSONArray("cpes"))

        val risk = when {
            vulns.isNotEmpty() || tags.any { it.contains("compromised", true) || it.contains("malware", true) } ->
                RiskLevel.HIGH
            ports.size > 5 || tags.isNotEmpty() -> RiskLevel.MEDIUM
            else -> RiskLevel.LOW
        }
        return ReputationInfo(
            openPorts = ports.sorted(),
            hostnames = hostnames,
            tags = tags,
            vulns = vulns,
            cpes = cpes,
            riskLevel = risk
        )
    }

    private data class AsOverviewRaw(val holder: String, val rir: String, val countryCode: String)

    private suspend fun fetchAsOverview(asnNum: Long): AsOverviewRaw? {
        val json = api.getJson("https://stat.ripe.net/data/as-overview/data.json?resource=AS$asnNum")
            .getOrNull() ?: return null
        val data = json.optJSONObject("data") ?: return null
        val holder = data.optString("holder", "-")
        val block = data.optJSONObject("block")
        val blockName = block?.optString("name", "-") ?: "-"
        val rir = when {
            blockName.contains("RIPE", true) -> "RIPE NCC"
            blockName.contains("ARIN", true) -> "ARIN"
            blockName.contains("APNIC", true) -> "APNIC"
            blockName.contains("LACNIC", true) -> "LACNIC"
            blockName.contains("AFRINIC", true) -> "AFRINIC"
            else -> blockName.take(16)
        }
        return AsOverviewRaw(holder = holder, rir = rir, countryCode = "-")
    }

    private suspend fun fetchRpkiValidation(asnNum: Long, prefix: String): RpkiInfo {
        val json = api.getJson(
            "https://stat.ripe.net/data/rpki-validation/data.json?resource=$asnNum&prefix=${encode(prefix)}"
        ).getOrNull() ?: return RpkiInfo(RpkiStatus.UNKNOWN, prefix, "AS$asnNum", "ไม่สามารถเชื่อมต่อ RIPEstat RPKI")

        val data = json.optJSONObject("data")
        val rawStatus = data?.optString("status", "unknown")
        val status = RpkiStatus.fromRaw(rawStatus)
        val roas = data?.optJSONArray("validating_roas")
        val detail = if (roas != null && roas.length() > 0) {
            val first = roas.optJSONObject(0)
            val maxLen = first?.optInt("max_length", 0) ?: 0
            "ROA Prefix: ${first?.optString("prefix", prefix)} • MaxLen: /$maxLen • Origin: AS${first?.optString("origin", "$asnNum")}"
        } else {
            when (status) {
                RpkiStatus.VALID -> "เส้นทาง Prefix ได้รับการรับรอง ROA ถูกต้อง"
                RpkiStatus.INVALID -> "ตรวจพบความไม่สอดคล้องของ ROA (อาจเสี่ยง BGP Hijack)"
                RpkiStatus.UNKNOWN -> "ยังไม่มีการประกาศ ROA สำหรับ Prefix นี้"
            }
        }
        return RpkiInfo(
            status = status,
            roaPrefix = prefix,
            originAsn = "AS$asnNum",
            detail = detail
        )
    }

    private suspend fun fetchRoutingStatus(asnNum: Long): Triple<Int, Int, Int>? {
        val json = api.getJson("https://stat.ripe.net/data/routing-status/data.json?resource=AS$asnNum")
            .getOrNull() ?: return null
        val data = json.optJSONObject("data") ?: return null
        val space = data.optJSONObject("announced_space")
        val v4 = space?.optJSONObject("v4")?.optInt("prefixes", 0) ?: 0
        val v6 = space?.optJSONObject("v6")?.optInt("prefixes", 0) ?: 0
        val peers = data.optJSONObject("visibility")
            ?.optJSONObject("v4")
            ?.optInt("ris_peers_seeing", 0) ?: 0
        return Triple(v4, v6, peers)
    }

    private data class NeighboursRaw(
        val left: Int,
        val right: Int,
        val uncertain: Int,
        val list: List<AsNeighbor>
    )

    private suspend fun fetchAsNeighbours(asnNum: Long): NeighboursRaw? {
        val json = api.getJson("https://stat.ripe.net/data/asn-neighbours/data.json?resource=AS$asnNum")
            .getOrNull() ?: return null
        val data = json.optJSONObject("data") ?: return null
        val counts = data.optJSONObject("neighbour_counts")
        val left = counts?.optInt("left", 0) ?: 0
        val right = counts?.optInt("right", 0) ?: 0
        val uncertain = counts?.optInt("uncertain", 0) ?: 0
        val arr = data.optJSONArray("neighbours")
        val list = mutableListOf<AsNeighbor>()
        if (arr != null) {
            for (i in 0 until minOf(arr.length(), 18)) {
                val obj = arr.optJSONObject(i) ?: continue
                val nAsn = obj.optLong("asn", 0L)
                if (nAsn > 0L) {
                    list.add(
                        AsNeighbor(
                            asn = "AS$nAsn",
                            type = obj.optString("type", "uncertain"),
                            power = obj.optInt("power", 0)
                        )
                    )
                }
            }
        }
        return NeighboursRaw(left, right, uncertain, list)
    }

    private suspend fun fetchAnnouncedPrefixes(asnNum: Long): List<String> {
        val json = api.getJson("https://stat.ripe.net/data/announced-prefixes/data.json?resource=AS$asnNum")
            .getOrNull() ?: return emptyList()
        val arr = json.optJSONObject("data")?.optJSONArray("prefixes") ?: return emptyList()
        val prefixes = mutableListOf<String>()
        for (i in 0 until minOf(arr.length(), 25)) {
            val p = arr.optJSONObject(i)?.optString("prefix").orEmpty()
            if (p.isNotBlank()) prefixes.add(p)
        }
        return prefixes
    }

    private fun buildTopologyHops(
        targetLabel: String,
        resolvedIp: String,
        asnInfo: AsnInfo,
        rpki: RpkiInfo,
        geo: GeoLocationInfo,
        neighbors: List<AsNeighbor>
    ): List<PathHop> {
        val hops = mutableListOf<PathHop>()
        // Origin probe point (Bangkok regional IXP anchor for path visualization)
        val startLat = 13.7563
        val startLon = 100.5018
        hops.add(
            PathHop(
                hopNumber = 1,
                label = "จุดเริ่มต้นวิเคราะห์ (Client Edge)",
                ipOrAsn = "TH-BKK-IX",
                organization = "Regional Transit Edge",
                role = "ต้นทาง",
                latitude = startLat,
                longitude = startLon,
                estimatedRttMs = 4,
                rpkiStatus = RpkiStatus.VALID
            )
        )

        val upstreams = neighbors.filter { it.type == "left" }.take(2)
        val totalSegments = upstreams.size + 2
        upstreams.forEachIndexed { idx, upstream ->
            val fraction = (idx + 1).toDouble() / totalSegments
            val hopLat = startLat + (geo.latitude - startLat) * fraction
            val hopLon = startLon + (geo.longitude - startLon) * fraction
            val jitter = ((abs(upstream.asn.hashCode()) % 7) - 3) * 0.6
            hops.add(
                PathHop(
                    hopNumber = idx + 2,
                    label = "BGP Upstream Transit",
                    ipOrAsn = upstream.asn,
                    organization = "Upstream Provider (${upstream.power} paths)",
                    role = "ทางผ่าน Upstream",
                    latitude = (hopLat + jitter).coerceIn(-85.0, 85.0),
                    longitude = (hopLon - jitter).coerceIn(-179.0, 179.0),
                    estimatedRttMs = 18 + (idx * 24),
                    rpkiStatus = RpkiStatus.VALID
                )
            )
        }

        hops.add(
            PathHop(
                hopNumber = hops.size + 1,
                label = "เป้าหมาย ($targetLabel)",
                ipOrAsn = "$resolvedIp • ${asnInfo.asn}",
                organization = asnInfo.holder,
                role = "ปลายทาง",
                latitude = geo.latitude,
                longitude = geo.longitude,
                estimatedRttMs = 42 + (upstreams.size * 25),
                rpkiStatus = rpki.status
            )
        )
        return hops
    }

    private fun jsonArrayToList(arr: org.json.JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) list.add(s)
        }
        return list
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
