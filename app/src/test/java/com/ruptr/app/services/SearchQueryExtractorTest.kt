package com.ruptr.app.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryExtractorTest {
    @Test
    fun `extracts and decodes a browser search parameter`() {
        assertEquals(
            "uncensored private footage",
            SearchQueryExtractor.extract("https://www.google.com/search?q=uncensored+private+footage"),
        )
    }

    @Test
    fun `does not classify a normal hostname as a search`() {
        assertNull(SearchQueryExtractor.extract("example.org"))
        assertNull(SearchQueryExtractor.extract("https://example.org/articles"))
    }

    @Test
    fun `accepts a short pending search from the address bar`() {
        assertEquals("healthy evening routine", SearchQueryExtractor.extract("healthy evening routine"))
    }

    @Test
    fun `feature extraction is fixed size and carries protective context`() {
        val riskFeatures = ExplicitQueryFeatureExtractor.features("uncensored private footage")
        val educationFeatures = ExplicitQueryFeatureExtractor.features("sexual health education research")

        assertEquals(ExplicitQueryFeatureExtractor.FEATURE_COUNT, riskFeatures.size)
        assertTrue(riskFeatures[3] > 0f)
        assertTrue(educationFeatures[9] > 0f)
        assertTrue(educationFeatures[10] > 0f)
    }

    @Test
    fun `reads the submitted query only from a results URL`() {
        assertEquals(
            "uncensored private footage",
            SearchQueryExtractor.submittedQuery("google.com/search?q=uncensored+private+footage&hl=en"),
        )
        assertEquals(null, SearchQueryExtractor.submittedQuery("example.com/articles/latest"))
        assertEquals(null, SearchQueryExtractor.submittedQuery("Example Domain page title"))
    }

    @Test
    fun `local model only blocks a high confidence query risk`() {
        val model = OnDeviceExplicitContentClassifier()

        assertTrue(model.isHighConfidenceRisk("uncensored private footage"))
        assertTrue(!model.isHighConfidenceRisk("healthy evening routine"))
        assertTrue(!model.isHighConfidenceRisk("incognito cricket scores"))
    }
}
