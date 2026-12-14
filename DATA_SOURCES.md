# Data sources

xml-consumer reads public data from US government services. It is not affiliated with or endorsed by
any of them. This page summarises their terms as read on 13 December 2026; the linked pages are
authoritative.

> **Not for medical, safety or operational use.** Do not use this tool to make decisions about
> medication, severe weather, earthquake response or flight. Use the publisher's official service.

## Medicine labels: DailyMed

- **Publisher:** US National Library of Medicine (NLM)
- **URL:** `https://dailymed.nlm.nih.gov/dailymed/services/v2/spls.xml` and `.../spls/{setid}.xml`
  ([web service documentation](https://dailymed.nlm.nih.gov/dailymed/app-support-web-services.cfm))
- **Updates:** as manufacturers submit labels; search results carry the database publication date
- **Terms:** [NLM web policies](https://www.nlm.nih.gov/web_policies.html). US government works may
  be reused freely; NLM asks to be credited as *"Source: National Library of Medicine."* Label
  content is written by manufacturers, and NLM notes that material from non-government parties may
  be protected by copyright.

## Weather alerts: National Weather Service

- **Publisher:** NOAA / National Weather Service
- **URL:** `https://api.weather.gov/alerts/active.atom` (optionally `?area=CA`)
  ([API documentation](https://www.weather.gov/documentation/services-web-api))
- **Updates:** continuously, as alerts are issued, changed and expire
- **Terms:** [NWS disclaimer](https://www.weather.gov/disclaimer). Public domain unless noted
  otherwise. Do not claim it as your own, imply endorsement, or present modified data as official.
  The API has an unpublished rate limit and asks clients to identify themselves with a
  `User-Agent`.

## Earthquakes: USGS Earthquake Hazards Program

- **Publisher:** US Geological Survey
- **URL:** `https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/all_{hour,day,week,month}.quakeml`
  ([feed documentation](https://earthquake.usgs.gov/earthquakes/feed/v1.0/quakeml.php))
- **Updates:** the hour, day and week feeds every minute; see the feed page for the 30-day feed
- **Terms:** [USGS copyrights and credits](https://www.usgs.gov/information-policies-and-instructions/copyrights-and-credits).
  USGS-produced data is in the US public domain; please credit *"U.S. Geological Survey"*. Events may
  be contributed by regional networks, named in each event.

## Aviation weather: Aviation Weather Center

- **Publisher:** NOAA / National Weather Service, Aviation Weather Center
- **URL:** `https://aviationweather.gov/api/data/metar?format=xml&ids=KJFK`
  ([API documentation](https://aviationweather.gov/data/api/))
- **Updates:** most stations report hourly, with special reports in between
- **Terms:** [NWS disclaimer](https://www.weather.gov/disclaimer), as above. Limited to 100 requests
  per minute; the command line stays below that.

## QuakeML schema

`quakes --validate` downloads the QuakeML 1.2 schema from
[ETH Zurich](https://quake.ethz.ch/quakeml/) at run time. It is not redistributed here.

## Test fixtures

The files in `src/test/resources/fixtures` are small, trimmed samples of the feeds above, taken in
December 2026, with a few hand-written records added for edge cases. They are for testing only.
