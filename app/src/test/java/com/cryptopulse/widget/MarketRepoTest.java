package com.cryptopulse.widget;

import org.json.JSONException;
import org.junit.Test;

import static org.junit.Assert.*;

public class MarketRepoTest {
    private static final String ETH = "{'id':'ethereum','current_price':20}";
    private static final String TRX = "{'id':'tron','current_price':0.25}";

    private static String snapshot(String btc) {
        return ("[" + TRX + ",{'id':'bitcoin'," + btc + "}," + ETH + "]").replace('\'', '"');
    }

    @Test public void mapsByIdAndFillsChartGaps() throws Exception {
        MarketRepo.Quote[] quotes = MarketRepo.parse(snapshot(
                "'current_price':100,'sparkline_in_7d':{'price':[null,90,0,-2,\"Infinity\",95]}"));
        assertEquals(100, quotes[0].price, 0);
        assertEquals(20, quotes[1].price, 0);
        assertEquals(0.25, quotes[2].price, 0);
        assertArrayEquals(new double[]{90,90,90,90,90,95}, quotes[0].series, 0);
        assertNull(quotes[1].series);
    }

    @Test public void rejectsIncompleteSnapshotsIncludingDuplicates() {
        assertThrows(JSONException.class, () -> MarketRepo.parse("[]"));
        assertThrows(JSONException.class, () -> MarketRepo.parse(
                ("[" + ETH + "," + ETH + "," + TRX + "]").replace('\'', '"')));
    }

    @Test public void rejectsInvalidPrices() {
        for (String value : new String[]{"null", "0", "-1", "'NaN'", "'Infinity'"}) {
            assertThrows(JSONException.class,
                    () -> MarketRepo.parse(snapshot("'current_price':" + value)));
        }
    }

    @Test public void usesFallbackForInvalidPercentage() throws Exception {
        MarketRepo.Quote btc = MarketRepo.parse(snapshot("'current_price':100,"
                + "'price_change_percentage_24h_in_currency':'Infinity',"
                + "'price_change_percentage_24h':-2,'price_change_percentage_7d_in_currency':'Infinity'"))[0];
        assertEquals(-2, btc.change24h, 0);
        assertTrue(Double.isNaN(btc.change7d));
    }

    @Test public void directionMatchesRoundedPercentage() {
        assertEquals("▼ 0.01%", Fmt.percent(-0.005));
        assertEquals("▲ 0.01%", Fmt.percent(0.005));
        assertEquals("0.00%", Fmt.percent(-0.0049));
    }
}
