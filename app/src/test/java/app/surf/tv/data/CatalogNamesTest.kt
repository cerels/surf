package app.surf.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class CatalogNamesTest {
    private val spanish = Locale.forLanguageTag("es")
    private val russian = Locale.forLanguageTag("ru")

    @Test
    fun countriesUseTheSystemNames() {
        assertEquals("Colombia", CatalogNames.country("co", spanish))
        assertEquals("Alemania", CatalogNames.country("de", spanish))
    }

    @Test
    fun ukIsTheUnitedKingdom() {
        assertEquals("United Kingdom", CatalogNames.country("uk", Locale.ENGLISH))
    }

    @Test
    fun codesThatAreNotCountriesGetNoName() {
        assertNull(CatalogNames.country("int", spanish))
        assertNull(CatalogNames.country("undefined", spanish))
    }

    @Test
    fun threeLetterLanguageCodesAreNamedAndCapitalised() {
        assertEquals("Español", CatalogNames.language("spa", spanish))
        assertEquals("Английский", CatalogNames.language("eng", russian))
    }

    @Test
    fun unknownLanguagesFallBack() {
        assertNull(CatalogNames.language("zzz", spanish))
    }

    @Test
    fun onlyKnownGroupsAreTranslated() {
        assertEquals(app.surf.tv.R.string.category_news, CatalogNames.groupRes("News"))
        assertEquals(app.surf.tv.R.string.group_other, CatalogNames.groupRes(CatalogNames.OTHER_GROUP))
        assertNull(CatalogNames.groupRes("My own group"))
    }
}
