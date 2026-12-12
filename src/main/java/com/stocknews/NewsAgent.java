package com.stocknews;

import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class NewsAgent {
    private static final Map<String, String> COMPANIES = new LinkedHashMap<>();
    private static final Map<String, Integer> POSITIVE = new LinkedHashMap<>();
    private static final Map<String, Integer> NEGATIVE = new LinkedHashMap<>();
    private static final Map<String, String> TICKER_ALIASES = new HashMap<>();

    static {
        TICKER_ALIASES.put("SBI", "SBIN");
        TICKER_ALIASES.put("ZOMATO", "ETERNAL");
        TICKER_ALIASES.put("TATAMOTORS", "TMPV");

        put("RELIANCE", "Reliance Industries"); put("TCS", "Tata Consultancy Services");
        put("HDFCBANK", "HDFC Bank"); put("ICICIBANK", "ICICI Bank"); put("INFY", "Infosys");
        put("BHARTIARTL", "Bharti Airtel"); put("ITC", "ITC"); put("SBI", "State Bank of India");
        put("LICI", "LIC"); put("LT", "Larsen & Toubro"); put("AXISBANK", "Axis Bank");
        put("KOTAKBANK", "Kotak Mahindra Bank"); put("M&M", "Mahindra & Mahindra");
        put("SUNPHARMA", "Sun Pharmaceutical"); put("TITAN", "Titan Company");
        put("NTPC", "NTPC"); put("TATAMOTORS", "Tata Motors"); put("MARUTI", "Maruti Suzuki");
        put("HAL", "Hindustan Aeronautics"); put("ADANIENT", "Adani Enterprises");
        put("ADANIPORTS", "Adani Ports"); put("BAJFINANCE", "Bajaj Finance");
        put("BAJAJFINSV", "Bajaj Finserv"); put("BEL", "Bharat Electronics");
        put("BSE", "BSE"); put("ZOMATO", "Zomato"); put("ONGC", "ONGC");

        String[] positive = {"surge","soar","gain","gains","rises","rise","record","beats","beat","strong","profit","upgrade","buy","order","contract","expansion","approval","approved","bullish","high","growth","acquisition","breakout","rally","investment","launch"};
        for (String word : positive) POSITIVE.put(word, 1);
        String[] negative = {"fall","falls","drop","drops","decline","weak","loss","losses","downgrade","sell","penalty","fine","warning","bearish","fraud","delay","downgraded","crash","cut","slump"};
        for (String word : negative) NEGATIVE.put(word, -1);
    }

    private static void put(String symbol, String company) {
        COMPANIES.put(symbol, company);
    }

    public List<StockSignal> analyzeLatestNews() throws Exception {
        Map<String, Candidate> candidates = new LinkedHashMap<>();
        Map<String, Double> priceCache = new HashMap<>();
        List<StockSignal> result = new ArrayList<>();
        List<String> feeds = List.of(
            "https://www.moneycontrol.com/rss/latestnews.xml",
            "https://economictimes.indiatimes.com/markets/stocks/rssfeeds/2146842.cms",
            "https://economictimes.indiatimes.com/markets/stocks/earnings/rssfeeds/23293966.cms",
            "https://feeds.feedburner.com/NDTVProfit-Latest",
            "https://www.livemint.com/rss/markets",
            "https://www.business-standard.com/rss/markets-106.rss",
            "https://www.thehindubusinessline.com/markets/feeder/default.rss",
            "https://news.google.com/rss/search?q=HDFC+stocks+Indian+markets+when:7d&hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/search?q=StockEdge+India+stock+market+when:7d&hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/search?q=INDmoney+Indian+stock+market+when:7d&hl=en-IN&gl=IN&ceid=IN:en"
        );

        for (String feedUrl : feeds) {
            try {
                HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build();
                HttpRequest request = HttpRequest.newBuilder(URI.create(feedUrl)).timeout(Duration.ofSeconds(20)).header("User-Agent", "StockNewsAgent/1.0").GET().build();
                HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() >= 400) continue;

                SyndFeed feed = new SyndFeedInput().build(new XmlReader(new java.io.ByteArrayInputStream(response.body())));
                for (SyndEntry entry : feed.getEntries()) {
                    String title = entry.getTitle() == null ? "" : entry.getTitle();
                    String description = entry.getDescription() == null ? "" : entry.getDescription().getValue();
                    Instant published = entry.getPublishedDate() == null
                        ? (entry.getUpdatedDate() == null ? null : entry.getUpdatedDate().toInstant())
                        : entry.getPublishedDate().toInstant();

                    if (published == null) continue;
                    Instant now = Instant.now();
                    long ageHours = ChronoUnit.HOURS.between(published, now);
                    if (ageHours < 0 || ageHours > 168) continue;

                    String text = (title + " " + stripHtml(description)).toLowerCase(Locale.ROOT);

                    for (Map.Entry<String, String> stock : COMPANIES.entrySet()) {
                        if (containsStock(text, stock.getKey(), stock.getValue())) {
                            int sentiment = sentiment(text);
                            int ageScore = ageHours <= 24 ? 20 : ageHours <= 72 ? 10 : 0;
                            int score = ageScore + sentiment * 15;

                            String sentimentName = sentiment > 0 ? "Positive" : sentiment < 0 ? "Negative" : "Neutral";
                            double currentPrice = priceCache.computeIfAbsent(stock.getKey(), this::fetchCurrentPrice);
                            double entryPrice = currentPrice;
                            boolean positive = "Positive".equals(sentimentName);
                            double targetPrice = currentPrice > 0 ? round(currentPrice * (positive ? 1.05 : 1.02)) : 0;
                            double stopLoss = currentPrice > 0 ? round(currentPrice * (positive ? 0.97 : 0.985)) : 0;
                            double reward = targetPrice > 0 ? targetPrice - entryPrice : 0;
                            double risk = entryPrice > 0 ? entryPrice - stopLoss : 0;
                            double riskRewardRatio = risk > 0 ? round(reward / risk) : 0;

                            String newsDate = published.atZone(ZoneId.of("Asia/Kolkata"))
                                .format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"));
                            int holdDays = positive ? 7 : "Negative".equals(sentimentName) ? 2 : 5;

                            result.add(new StockSignal(stock.getKey(), stock.getValue(), score,
                                sentimentName, title, sourceName(feedUrl, feedUrl),
                                entry.getLink() == null ? feedUrl : entry.getLink(),
                                currentPrice, entryPrice, targetPrice, stopLoss, riskRewardRatio,
                                0, newsDate, holdDays));
                        }
                    }
                }
            } catch (Exception ignored) {
                // Keep app available if one feed is unavailable.
            }
        }

        result.removeIf(signal -> signal.getScore() <= 0);
        result.sort(Comparator.comparingInt(StockSignal::getScore).reversed()
            .thenComparing(StockSignal::getSymbol));
        for (int i = 0; i < result.size(); i++) {
            result.get(i).setSerial(i + 1);
        }
        if (result.isEmpty()) throw new IllegalStateException("No matching stock news was available. Check internet access or try again later.");
        return result;
    }

    private boolean containsStock(String text, String symbol, String company) {
        String lowerCompany = company.toLowerCase(Locale.ROOT);
        String lowerSymbol = symbol.toLowerCase(Locale.ROOT);
        return text.contains(" " + lowerSymbol + " ") || text.contains(lowerCompany)
            || text.startsWith(lowerSymbol + " ") || text.contains("(" + lowerSymbol + ")");
    }

    private int sentiment(String text) {
        int score = 0;
        for (String word : POSITIVE.keySet()) if (text.contains(word)) score += POSITIVE.get(word);
        for (String word : NEGATIVE.keySet()) if (text.contains(word)) score += NEGATIVE.get(word);
        return score;
    }

    private String stripHtml(String html) {
        return html.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
    }

    private String sourceName(String url, String feedUrl) {
        try {
            String host = URI.create(url).getHost();
            if (host == null) return "News RSS";
            if (host.contains("moneycontrol")) return "Moneycontrol";
            if (host.contains("economictimes")) return "Economic Times";
            if (host.contains("ndtv")) return "NDTV Profit";
            if (host.contains("livemint")) return "Mint";
            if (host.contains("business-standard")) return "Business Standard";
            if (host.contains("businessline")) return "BusinessLine";
            if (host.contains("news.google")) {
                if (feedUrl.contains("HDFC")) return "HDFC / Google News";
                if (feedUrl.contains("StockEdge")) return "StockEdge / Google News";
                if (feedUrl.contains("INDmoney")) return "INDmoney / Google News";
                return "Google News";
            }
            return host;
        } catch (Exception e) { return "News RSS"; }
    }

    private static class Candidate {
        final String symbol;
        final String company;
        int score;
        String sentiment = "Neutral";
        String headline = "";
        String source = "";
        String url = "";

        Candidate(String symbol, String company, int score) {
            this.symbol = symbol;
            this.company = company;
            this.score = score;
        }
    }

    private double fetchCurrentPrice(String symbol) {
        String tickerSymbol = TICKER_ALIASES.getOrDefault(symbol, symbol)
            .replace("&", "%26").replace(".", "-");

        for (String range : List.of("1d", "5d")) {
            try {
                URI uri = URI.create("https://query1.finance.yahoo.com/v8/finance/chart/"
                    + tickerSymbol + ".NS?range=" + range + "&interval=1d");
                HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
                HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(12))
                    .header("User-Agent", "Mozilla/5.0").GET().build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) continue;

                java.util.regex.Matcher regular = java.util.regex.Pattern
                    .compile("\\\"regularMarketPrice\\\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)")
                    .matcher(response.body());
                if (regular.find()) {
                    double price = Double.parseDouble(regular.group(1));
                    if (price > 0) return price;
                }

                java.util.regex.Matcher closes = java.util.regex.Pattern
                    .compile("\\\"close\\\"\\s*:\\s*\\[(.*?)\\]")
                    .matcher(response.body());
                if (closes.find()) {
                    String[] values = closes.group(1).split(",");
                    for (int i = values.length - 1; i >= 0; i--) {
                        if (!values[i].trim().equals("null")) {
                            try {
                                double price = Double.parseDouble(values[i].trim());
                                if (price > 0) return price;
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return 0;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}