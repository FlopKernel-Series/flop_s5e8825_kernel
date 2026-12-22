package me.weishu.kernelsu.data.modulestore

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoHttpTest {
    @Test
    fun invalidPortReturnsFailure() = runBlocking {
        val result = RepoHttp.get("http://example.com:18http://example.org/json/modules.json")

        assertTrue(result.exceptionOrNull() is RepoHttpException)
    }
}
