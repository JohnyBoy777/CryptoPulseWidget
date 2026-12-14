package com.cryptopulse.widget;

/** Список монет и привязка к элементам разметки виджета. */
final class Coins {
    private Coins() {
    }

    static final int COUNT = 3;

    static final String[] IDS = {"bitcoin", "ethereum", "tron"};
    static final String[] SYMBOLS = {"BTC", "ETH", "TRX"};
    /** Символ для значка, если логотип ещё не скачан. */
    static final String[] GLYPHS = {"₿", "Ξ", "T"};
    static final int[] BRAND = {0xFFF7931A, 0xFF627EEA, 0xFFE50914};

    static final int[] ROW = {R.id.row_btc, R.id.row_eth, R.id.row_trx};
    static final int[] LOGO = {R.id.logo_btc, R.id.logo_eth, R.id.logo_trx};
    static final int[] PRICE = {R.id.price_btc, R.id.price_eth, R.id.price_trx};
    static final int[] CHANGE = {R.id.chg_btc, R.id.chg_eth, R.id.chg_trx};
    static final int[] CHART = {R.id.chart_btc, R.id.chart_eth, R.id.chart_trx};

    static int indexOf(String id) {
        for (int i = 0; i < COUNT; i++) {
            if (IDS[i].equals(id)) {
                return i;
            }
        }
        return -1;
    }
}
