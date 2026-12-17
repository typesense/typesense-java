# Typesense Java Client ☕ 🔍

Java client library for accessing the HTTP API of [Typesense](https://typesense.org) search engine.

[Typesense](https://typesense.org) is an open source search engine for developers and AI agents. It combines typo-tolerant keyword search with vector, semantic, hybrid, and geo search through one REST API. The quickest way to get a server is [Typesense Cloud](https://cloud.typesense.org), which runs it as a managed cluster. The server is open source, so you can also self-host it.

## Documentation

- [Typesense API reference](https://typesense.org/docs/latest/api/): every endpoint, with Java examples.
- [Java client reference](https://javadoc.io/doc/org.typesense/typesense-java): the generated Javadoc on javadoc.io.
- [Build a search application](https://typesense.org/docs/guide/building-a-search-application.html): a walk-through from creating a collection to the first search.
- [llms.txt](https://typesense.org/docs/llms.txt): an index of the documentation for LLMs and coding agents. [llms-full.txt](https://typesense.org/docs/llms-full.txt) has the whole documentation in one file.
- Markdown with only Java samples: on docs pages that have code samples, replace `.html` with `.java.md`, for example [search.java.md](https://typesense.org/docs/latest/api/search.java.md).

## Installation

The client is available on Maven central:

```groovy
dependencies {
    implementation 'org.typesense:typesense-java:2.1.0'
}
```

```xml
<dependency>
    <groupId>org.typesense</groupId>
    <artifactId>typesense-java</artifactId>
    <version>2.1.0</version>
</dependency>
```

```java
import java.time.Duration;
import java.util.*;

import org.typesense.api.*;
import org.typesense.model.*;
import org.typesense.resources.*;
```

## Compatibility
`typesense-java` is compatible with Java versions 8+ and Android SDK versions 26+

## Get a Typesense server

To use this client you need a Typesense host and an API key.

- **Typesense Cloud:** a managed cluster, with no servers to run or upgrade. [Create a cluster](https://cloud.typesense.org), then generate API keys from the cluster's page. Your nodes look like `xxx.a1.typesense.net`, on port `443` over `https`. A new account can start with a free-tier cluster.
- **Self-hosted:** run the open source server on your own infrastructure. With Docker:

  ```shell
  docker run -p 127.0.0.1:8108:8108 -v "$(pwd)/typesense-data:/data" typesense/typesense:30.2 \
    --data-dir /data --api-key=xyz --enable-cors
  ```

  Your node is then `localhost`, on port `8108` over `http`. See the [installation guide](https://typesense.org/docs/guide/install-typesense.html) for packages and binaries.

Both run the same server and API, so this client works the same with either.

## Usage

### Create a new client
```java
List<Node> nodes = new ArrayList<>();
nodes.add(
  new Node(
    "https",                // local server: "http"
    "xxx.a1.typesense.net", // local server: "localhost"
    "443"                   // local server: "8108"
  )
);

Configuration configuration = new Configuration(nodes, Duration.ofSeconds(2), "YOUR_API_KEY");

Client client = new Client(configuration);
 ```

### Create a new collection
```java
List<Field> fields = new ArrayList<>();
fields.add(new Field().name("countryName").type(FieldTypes.STRING));
fields.add(new Field().name("capital").type(FieldTypes.STRING));
fields.add(new Field().name("gdp").type(FieldTypes.INT32).facet(true).sort(true));

CollectionSchema collectionSchema = new CollectionSchema();
collectionSchema.name("Countries").fields(fields).defaultSortingField("gdp");

client.collections().create(collectionSchema);
```

### Create a new collection from JSON file
```java
String schemaJson = new String(
    Files.readAllBytes(Paths.get("schema.json")),
    StandardCharsets.UTF_8
);
client.collections().create(schemaJson);
```

### Index a document
```java
Map<String, Object> hmap = new HashMap<>();
hmap.put("countryName","India");
hmap.put("capital","Delhi");
hmap.put("gdp", 10);

client.collections("Countries").documents().create(hmap);
```

### Upserting a document
```java
Map<String, Object> hmap = new HashMap<>();
hmap.put("countryName","India");
hmap.put("capital","Delhi");
hmap.put("gdp", 5);

client.collections("Countries").documents().upsert(hmap);
```

### Import batch of documents
```java
ImportDocumentsParameters queryParameters = new ImportDocumentsParameters();
queryParameters.action(IndexAction.CREATE);

String documentList = "{\"countryName\": \"India\", \"capital\": \"Washington\", \"gdp\": 5215}\n" +
                      "{\"countryName\": \"Iran\", \"capital\": \"London\", \"gdp\": 5215}";
// Import your document as JSONL string from a file.
client.collections("Countries").documents().import_(documentList, queryParameters);
```

### Search in a collection
```java
SearchParameters searchParameters = new SearchParameters()
                                        .q("tokoyo")
                                        .queryBy("countryName,capital")
                                        .prefix("true,false");
SearchResult searchResult = client.collections("Countries").documents().search(searchParameters);
```

### Update a document
```java
Map<String, Object> hmap = new HashMap<>();
hmap.put("gdp", 8);
client.collections("Countries").documents("28").update(hmap);
```

### Retrieve a document
```java
client.collections("Countries").documents("28").retrieve();
```

### Delete a document
```java
client.collections("Countries").documents("28").delete();
```

### Delete documents using query
```java
DeleteDocumentsParameters deleteDocumentsParameters = new DeleteDocumentsParameters();
deleteDocumentsParameters.filterBy("gdp:=[2,8]");
deleteDocumentsParameters.batchSize(10);

client.collections("Countries").documents().delete(deleteDocumentsParameters);
```

### Retrieve a collection
```java
client.collections("Countries").retrieve();
```

### Retrieve all collections
```java
client.collections().retrieve();
```

### Drop a collection
```java
client.collections("Countries").delete();   
```

### Export a collection
```java
client.collections("Countries").documents().export();
```

### Create an analytics rule
An analytics rule tells the server which events to record for a collection. This rule records click events on `Countries`. `create` takes a list, so one request can create several rules.
```java
AnalyticsRuleCreate analyticsRule = new AnalyticsRuleCreate()
        .name("country-clicks")
        .type(AnalyticsRuleType.LOG)
        .eventType("click")
        .collection("Countries");

client.analytics().rules().create(Arrays.asList(analyticsRule));
```

`AnalyticsRuleType.COUNTER`, `AnalyticsRuleType.POPULAR_QUERIES` and `AnalyticsRuleType.NOHITS_QUERIES` need `params` as well. See [analytics and query suggestions](https://typesense.org/docs/latest/api/analytics-query-suggestions.html) for what each type records.

### Retrieve all analytics rules
```java
List<org.typesense.model.AnalyticsRule> rules = client.analytics().rules().retrieve();
```

### Retrieve a single analytics rule
```java
org.typesense.model.AnalyticsRule rule = client.analytics().rules("country-clicks").retrieve();
```

### Create an analytics event
```java
AnalyticsEvent analyticsEvent = new AnalyticsEvent()
        .name("country-clicks")
        .eventType("click")
        .data(new AnalyticsEventData()
                .docId("28")
                .userId("user_456"));

client.analytics().events().create(analyticsEvent);
```

### Delete an analytics rule
```java
client.analytics().rules("country-clicks").delete();
```

### Upsert a stopwords set
```java
List<String> stopwords = new ArrayList<>();
stopwords.add("the");
stopwords.add("of");
stopwords.add("and");

StopwordsSetUpsertSchema stopwordsSet = new StopwordsSetUpsertSchema();
stopwordsSet.stopwords(stopwords);

client.stopwords().upsert("common-words", stopwordsSet);
```

### Retrieve a stopwords set
```java
StopwordsSetRetrieveSchema set = client.stopwords("common-words").retrieve();
```

### Retrieve all stopwords sets
```java
StopwordsSetsRetrieveAllSchema sets = client.stopwords().retrieve();
```

### Delete a stopwords set
```java
client.stopwords("common-words").delete();
```

### Create an API key
```java
ApiKeySchema apiKeySchema = new ApiKeySchema();
List<String> actionValues = new ArrayList<>();
List<String> collectionValues = new ArrayList<>();

actionValues.add("*");
collectionValues.add("*");

apiKeySchema.description("Admin Key").actions(actionValues).collections(collectionValues);

client.keys().create(apiKeySchema);
```

### Create search only API key
```java
ApiKeySchema apiKeySchema = new ApiKeySchema();
List<String> actionValues = new ArrayList<>();
List<String> collectionValues = new ArrayList<>();

actionValues.add("documents:search");
collectionValues.add("Countries");

apiKeySchema.description("Search only Key").actions(actionValues).collections(collectionValues);

client.keys().create(apiKeySchema);
```

### Retrieve an API key
```java
client.keys(6L).retrieve();
```

### List all the API keys
```java
client.keys().retrieve();
```

### Delete an API keys
```java
client.keys(6L).delete();
```

### Create or update a curation set
A curation set holds rules that pin or hide documents for matching queries. The server applies a curation set to each collection that lists it in `curation_sets`. See [curation](https://typesense.org/docs/latest/api/curation.html) for the rule options.
```java
CurationItemCreateSchema curationItem = new CurationItemCreateSchema()
        .id("new-york")
        .rule(new CurationRule().query("new york").match(CurationRule.MatchEnum.EXACT))
        .includes(Arrays.asList(
                new CurationInclude().id("422").position(1),
                new CurationInclude().id("54").position(2)))
        .excludes(Arrays.asList(new CurationExclude().id("287")));

client.curationSets().upsert("country-curations", new CurationSetCreateSchema().items(Arrays.asList(curationItem)));
```

### Retrieve a curation set
```java
client.curationSet("country-curations").retrieve();
```

### List all curation sets
```java
client.curationSets().retrieve();
```

### Delete a curation set
```java
client.curationSet("country-curations").delete();
```

### Upsert an Alias
```java
CollectionAliasSchema collectionAliasSchema = new CollectionAliasSchema();
collectionAliasSchema.collectionName("Countries");

client.aliases().upsert("countries2", collectionAliasSchema);
```

### Retrieve an Alias
```java
client.aliases("countries2").retrieve();
```

### List all Aliases
```java
client.aliases().retrieve();
```

### Delete an Alias
```java
client.aliases("countries2").delete();
```

### Create or update a synonym set
A synonym set holds synonym rules. This one has a multi-way rule and a one-way rule, where a search for `europe` also matches the three countries. See [synonyms](https://typesense.org/docs/latest/api/synonyms.html) for the rule options.
```java
SynonymItemSchema multiWay = new SynonymItemSchema()
        .id("country-synonyms")
        .synonyms(Arrays.asList("France", "Germany", "Sweden"));
SynonymItemSchema oneWay = new SynonymItemSchema()
        .id("continent-synonyms")
        .root("europe")
        .synonyms(Arrays.asList("France", "Germany", "Sweden"));

client.synonymSets().upsert("country-synonyms", new SynonymSetCreateSchema().items(Arrays.asList(multiWay, oneWay)));
```

A search uses the synonym sets listed in its collection's schema (`new CollectionSchema().synonymSets(...)`), plus any it names in the search:
```java
SearchParameters searchParameters = new SearchParameters()
                                        .q("europe")
                                        .queryBy("countryName")
                                        .synonymSets("country-synonyms");
client.collections("Countries").documents().search(searchParameters);
```

### Retrieve a synonym set
```java
client.synonymSet("country-synonyms").retrieve();
```

### List all synonym sets
```java
client.synonymSets().retrieve();
```

### Delete a synonym set
```java
client.synonymSet("country-synonyms").delete();
```

### Create snapshot (for backups)
```java
Map<String, String> query = new HashMap<>();
query.put("snapshot_path","/tmp/typesense-data-snapshot");

client.operations.perform("snapshot",query);
```

### Re-elect Leader
```java
client.operations.perform("vote");
```

### Check health
```java
client.health.retrieve();
```

## Using Typesense with AI coding agents

Coding agents write better Typesense code when they read the current docs instead of relying on training data.

- Add this to your project's `AGENTS.md` (or `CLAUDE.md`, `.cursor/rules`, or your agent's equivalent):

  ```markdown
  This project uses Typesense through the org.typesense:typesense-java Java client (https://github.com/typesense/typesense-java).
  - Docs index for agents: https://typesense.org/docs/llms.txt
  - Java examples: on Typesense docs pages that have code samples, replace .html with .java.md, e.g. https://typesense.org/docs/latest/api/search.java.md
  - Use a search-only API key in any client-side code; keep the admin key on the server.
  ```

- If you use Typesense Cloud, connect your agent to the [Typesense Cloud MCP server](https://typesense.org/docs/guide/typesense-cloud/mcp-server.html) so it can create clusters and collections, import and search data, and manage API keys, within the permissions you grant when you connect it. In Claude Code, add the server:

  ```shell
  claude mcp add --transport http typesense-cloud https://cloud.typesense.org/mcp/v1
  ```

  Then open a new Claude Code session, run `/mcp`, select `typesense-cloud`, and choose Authenticate. The guide covers Codex, Cursor, VS Code, ChatGPT, and other MCP clients.

## Contributing

Please read [CONTRIBUTING.md](https://github.com/typesense/typesense-java/blob/master/CONTRIBUTING.md) for details on the process for submitting pull requests to this repository.

## License
`typesense-java` is distributed under the Apache 2 license.

## Support
Please open a Github issue or join our [Slack Community](https://join.slack.com/t/typesense-community/shared_invite/zt-mx4nbsbn-AuOL89O7iBtvkz136egSJg)
