# Polymarket display decisions

When comparing the app with the official site, open the same event or market slug, select the same chart range, and compare live prices close together. The site is a reference for what a figure means. The app can make that meaning clearer, for example by labeling both teams' chances directly. If the comparison requires DNS-over-HTTPS, configure it in the browser as well. The app's setting applies to its own requests.

## Match odds in search, watchlist, charts, and widgets

- Keep search on the optimized response. Show event volume and the league (`sport.name`, e.g. NBA) when supplied. Omit missing volume and display a reported zero. Load supplied team logo URLs with `AsyncImage`, falling back to the abbreviation. This keeps the cards informative without requesting a full search response or fetching metadata per card.
- Use the shared `matchOutcomes` for a recognized match. A two-team moneyline has two outcomes on one market. A three-way match has separate Yes/No markets for the first team, draw, and second team. Pair each label with the price and CLOB token at its actual outcome index, including when Yes is second. Keep team order when the favorite changes. Optimized search can omit the market type, and a spread can name both teams. If the winner market is ambiguous, use the ordinary event rows. [Match identification and cross-surface tests](../app/src/test/java/com/streamatico/polymarketviewer/data/model/gamma_api/MatchOutcomeTest.kt)
- Use the same series color for the line and its label even if another series has no history. A zero current price can still have a history. Keep successful lines visible if another request fails. [Chart history tests](../app/src/test/java/com/streamatico/polymarketviewer/ui/event_detail/ChartHistoryTest.kt)
- Request [Data API price history](https://docs.polymarket.com/api-reference/markets/get-a-tokens-price-history) with the outcome token ID and the chart's bucket width in seconds. Follow the cursor to the end before accepting a line. Only the last page contains the latest observation and any settlement price. The API returns points oldest first, so keep the last value when multiple observations round to the same chart time. [Request and pagination tests](../app/src/test/java/com/streamatico/polymarketviewer/data/repository/PriceHistoryTest.kt)
- Keep the selected range on short events and use the same finer bucket width for the request and chart. For example, `bitcoin-above-on-december-28-2026-4am-et` needs intraday detail on **1M** and **ALL**. For **ALL** on events created at least 30 days ago, use buckets of at least three hours because the API limits finer history to the last 30 days. Choose axis labels by the span of the returned prices. Draw a dot when a series has only one point and keep its exact time when there is only one token.

### Compact widgets

Give team names, draw, and percentages room before secondary metadata. Check that a full line of text fits at launcher sizes. The regression test measures visible text in the rendered `RemoteViews`. [Widget layout test](../app/src/androidTest/java/com/streamatico/polymarketviewer/ui/widget/EventWidgetLayoutTest.kt)

Glance renders several exact sizes from a snapshot. Bound bitmap sizes in `EventWidgetSnapshotBuilder` and share decoded images across sizes. Keep rows grouped in `EventWidget` to stay within the direct-child limit. Give new optional snapshot fields defaults so already pinned widgets can render after an update.

## Game time and market rules

Market details load by `NavKeys.MarketDetail(marketId)` and show the market's own `gameStartTime`. Event details show a game time only when the underlying market schedules identify one instant. For Dvalishvili–Yan the event's `startTime` and the bout time differed by nine hours. Trading opened (`acceptingOrdersTimestamp`) and estimated end (`endDate`) have separate labels. [UFC schedule fixture and ambiguity cases](../app/src/test/java/com/streamatico/polymarketviewer/data/model/gamma_api/EventDtoSerializationTest.kt)

In Compose use `localDateText` and `localDateTimeText` for dates. They account for the device time zone, formatting locale, and, for times, the user's 12/24-hour preference. Regression cases include crossing midnight in the local zone and formatting dates in Toki Pona. [Device locale tests](../app/src/androidTest/java/com/streamatico/polymarketviewer/ui/shared/LocalDateTimeTest.kt)

Offer **Show more** when the collapsed rules overflow at the actual screen width. A single paragraph can wrap past the limit. Preserve expansion on rotation and key it to the market and description. [Market rules tests](../app/src/androidTest/java/com/streamatico/polymarketviewer/ui/market_detail/MarketDescriptionTest.kt)

## Profile figures

The profile header takes **Positions Value** from `v2/value` and **Markets Traded** from `trades` in `v2/user-stats`. Both are aggregate figures. A missing value displays as a dash, and a reported zero displays as zero. For closed positions show realized P&L. For a rebate, show the cash amount without a share quantity. [Data API fixtures](../app/src/test/java/com/streamatico/polymarketviewer/data/model/PolymarketDtoContractTest.kt) · [Profile card tests](../app/src/androidTest/java/com/streamatico/polymarketviewer/ui/user_profile/ProfileCardTest.kt)

## Opening events from a browser

We set aside the browser-sharing prototype because a general text share target would offer the viewer for unrelated links. Manually enabling `polymarket.com` link handling would be hard to discover, and the request could undermine user trust. If revisited, the intended flow returns to the browser on Back and preserves the previous in-app search.
