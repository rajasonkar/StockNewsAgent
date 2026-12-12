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
import java.time.temporal.ChronoUnit;
import java.util.*;

public class NewsAgent {
    private static final Map<String, String> COMPANIES = new LinkedHashMap<>();
    private static final Map<String, Integer> POSITIVE = new LinkedHashMap<>();
    private static final Map<String, Integer> NEGATIVE = new LinkedHashMap<>();

    static {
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
        List<String> feeds = List.of(
            "https://www.moneycontrol.com/rss/latestnews.xml",
            "https://economictimes.indiatimes.com/markets/stocks/rssfeeds/2146842.cms",
            "https://economictimes.indiatimes.com/markets/stocks/earnings/rssfeeds/23293966.cms",
            "https://feeds.feedburner.com/NDTVProfit-Latest"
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
                    String text = (title + " " + stripHtml(description)).toLowerCase(Locale.ROOT);

                    for (Map.Entry<String, String> stock : COMPANIES.entrySet()) {
                        if (containsStock(text, stock.getKey(), stock.getValue())) {
                            int sentiment = sentiment(text);
                            Instant published = entry.getPublishedDate() == null
                                ? (entry.getUpdatedDate() == null ? Instant.now() : entry.getUpdatedDate().toInstant())
                                : entry.getPublishedDate().toInstant();
                            int ageHours = (int) ChronoUnit.HOURS.between(published, Instant.now());
                            int ageScore = ageHours <= 24 ? 20 : ageHours <= 72 ? 10 : 0;
                            int score = ageScore + sentiment * 15;

                            Candidate candidate = candidates.computeIfAbsent(stock.getKey(),
                                k -> new Candidate(stock.getKey(), stock.getValue(), -1000));
                            if (score > candidate.score) {
                                candidate.score = score;
                                candidate.sentiment = sentiment > 0 ? "Positive" : sentiment < 0 ? "Negative" : "Neutral";
                                candidate.headline = title;
                                candidate.source = sourceName(feedUrl);
                                candidate.url = entry.getLink() == null ? feedUrl : entry.getLink();
                            } else if (sentiment > 0 && score == candidate.score) {
                                candidate.score += 2;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
                // Keep app available if one feed is unavailable.
            }
        }

        List<StockSignal> result = new ArrayList<>();
        for (Candidate candidate : candidates.values()) {
            if (candidate.score > 0) {
                result.add(new StockSignal(candidate.symbol, candidate.company, candidate.score,
                    candidate.sentiment, candidate.headline, candidate.source, candidate.url));
            }
        }
        result.sort(Comparator.comparingInt(StockSignal::getScore).reversed());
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

    private String sourceName(String url) {
        try {
            String host = URI.create(url).getHost();
            if (host == null) return "News RSS";
            if (host.contains("moneycontrol")) return "Moneycontrol";
            if (host.contains("economictimes")) return "Economic Times";
            if (host.contains("ndtv")) return "NDTV Profit";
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
}
