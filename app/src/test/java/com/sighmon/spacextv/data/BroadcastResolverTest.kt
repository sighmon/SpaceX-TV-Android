package com.sighmon.spacextv.data

import org.junit.Assert.*
import org.junit.Test

class BroadcastResolverTest {
    private val resolver = BroadcastResolver()
    private fun script(name: String) = "https://abs.twimg.com/x-web/x-web/assets/$name.js"

    @Test fun relayRequestUsesRestIdAndRequiredGuestProviders() {
        val variables = resolver.tweetResultVariables("123")
        assertEquals("123", variables["restId"])
        assertEquals(true, variables["withFocalTweet"])
        assertFalse(variables.containsKey("tweetId"))
        assertEquals(5, variables.keys.count { it.startsWith("__relay_internal__pv__") })
        assertTrue(variables.filterKeys { it.startsWith("__relay_internal__pv__") }.values.all { it == false })
    }

    @Test fun discoversRelayAndLegacyQueryIds() {
        assertEquals("relay-id", resolver.tweetResultByRestIdQueryId("{id:`relay-id`,name:`TweetResultByRestId`}"))
        assertEquals("old-id", resolver.tweetResultByRestIdQueryId("queryId:\"old-id\",operationName:\"TweetResultByRestId\""))
        assertNull(resolver.tweetResultByRestIdQueryId("{id:`other`,name:`OtherQuery`}"))
    }

    @Test fun resolvesBacktickImportsAndPrioritizesStartup() {
        assertEquals(listOf(script("guest-token-a"), script("startup-a"), script("entry-a")),
            resolver.webScriptUrls("import `./entry-a.js`; import './startup-a.js'; import \"assets/guest-token-a.js\"", script("module")))
    }

    @Test fun smallImportsBeatBacklogButNotGuestCredentials() {
        val guest = script("guest-token-a")
        val fresh = script("z-new")
        val backlog = script("a-old")
        assertEquals(listOf(guest, fresh, backlog), resolver.nextWebScriptCandidates(listOf(fresh), listOf(guest, backlog), emptySet()))
        assertEquals(listOf(backlog), resolver.nextWebScriptCandidates(listOf(fresh), listOf(backlog, fresh), setOf(fresh)))
    }

    @Test fun largeBundlesKeepOnlyHighValueImportsAndShortTail() {
        val startup = script("startup-a")
        val backlog = script("backlog")
        val imports = (1..50).map { script("chunk-$it") } + startup
        val result = resolver.nextWebScriptCandidates(imports, listOf(backlog), emptySet())
        assertEquals(7, result.size)
        assertEquals(startup, result.first())
        assertEquals(backlog, result[1])
    }

    @Test fun acceptsBothResponseShapes() {
        for (key in listOf("tweetResult", "tweet_result_by_rest_id")) {
            val body = """{"data":{"$key":{"result":{"card":{"legacy":{"binding_values":[{"key":"broadcast_media_key","value":{"string_value":"media"}}]}}}}}}"""
            assertEquals("broadcast_media_key", resolver.tweetBindingValues(body).getJSONObject(0).getString("key"))
        }
    }

    @Test fun stubCardsProduceMissingStreamError() {
        for (card in listOf("""{"id":"stub"}""", """{"legacy":{}}""", "null")) {
            val error = assertThrows(IllegalStateException::class.java) {
                resolver.tweetBindingValues("""{"data":{"tweet_result_by_rest_id":{"result":{"card":$card}}}}""")
            }
            assertTrue(error.message.orEmpty().contains("No playable"))
        }
    }
}
