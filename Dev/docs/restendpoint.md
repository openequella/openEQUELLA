# REST API endpoints

The new architecture emphasizes communicating to the backend server via REST endpoints using JSON
representations. There is also a [GraphQL API](graphql.md), under active development; its only
consumer today is the Swing Admin Console, so a new endpoint for the New UI belongs here. GraphQL is
intended to become an option for New UI work as well, so it is worth a look before you start.

RestEasy 3.15.6.Final configured using [JAX-RS](https://docs.oracle.com/javaee/6/tutorial/doc/giepu.html) annotations and Jackson for JSON de/serialization.
On top of that Swagger annotations are used for documentation.

- [Add an endpoint](#adding-a-new-api-resource)
- [Important annotations](#important-annotations)
- [JSON de/serialization](#json-deserialization-with-jackson)
- [Creating URIs](#creating-uris)

### Adding a new API resource

Create your API resource class:

Java:

```java
@Path("testrest/")
@Api("Test rest")
// @Bind - if you need to wire in Guice
public class TestResource {

    @GET
    @Path("")
    @Produces("text/plain")
    public String myInstUrl(@Context UriInfo info)
    {
        return info.getBaseUri().toString();
    }
}
```

Scala:

```scala
@Path("testrest/")
@Api("Test rest")
class TestResource {

    @GET
    @Path("")
    @Produces("text/plain")
    def myInstUrl(@Context info: UriInfo): String =
        info.getBaseUri.toString

}
```

Register the class in [RestEasyServlet.java](../../Source/Plugins/Core/com.equella.core/src/com/tle/web/remoting/resteasy/RestEasyServlet.java).
There is no per-class wiring code to write - the servlet holds two static lists of resource classes
and iterates them, so you just add your class to the right one:

- **`apiClasses`** - use this for new code. These are registered via `BeanLocatorResource` and get
  normal Guice dependency injection.
- **`legacyGuiceApiClasses`** - the older path, for resources which reach services through
  `LegacyGuice`. These are instantiated and registered as singletons. Existing classes are being
  migrated off this list; don't add to it.

Voila! You should now have a new REST API accessible from `<insturl>/api/testrest` and it should show up on the Swagger docs.

### Don't stop at the server

If the New UI is going to call your endpoint, the server side is only half the job. Add the matching
method and types to the typed REST client in [oeq-ts-rest-api](../../oeq-ts-rest-api/), and
regenerate the io-ts codecs which validate server responses at runtime - see
[gen-io-ts](../../oeq-ts-rest-api/gen-io-ts/README.md). `react-front-end` depends on the built client,
so it is built first.

## Important annotations

| Annotation                             |                                                                                                                                                                                              |
| -------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `@javax.ws.rs.Path`                    | Your class needs to specify the base URI from which all methods are relative to. This itself is relative to the `<insturl>/api/`. Individual methods are relative to the class-level `@Path` |
| `@io.swagger.annotations.Api`          | This is the name that will show on the swagger api docs page.                                                                                                                                |
| `@io.swagger.annotations.ApiOperation` | This is the description that will show for a method on the api docs page.                                                                                                                    |

## JSON de/serialization with Jackson

Consider the following Java/Scala classes:

```java
public class JsonClassJava {

    private int field1;
    private String field2;
    private List<String> strings;

    public int getField1()
    {
        return field1;
    }

    public void setField1(int field1)
    {
        this.field1 = field1;
    }

    public String getField2()
    {
        return field2;
    }

    public void setField2(String field2)
    {
        this.field2 = field2;
    }

    public List<String> getStrings()
    {
        return strings;
    }

    public void setStrings(List<String> strings)
    {
        this.strings = strings;
    }
}
```

```scala
case class JsonClassScala(field1: Int, field2: Option[String], strings: Iterable[String])
```

Both can be translated into JSON such as:

```json
{
  "field1": 123,
  "field2": "My value",
  "strings": ["string1", "string2"]
}
```

They can be automatically converted to/from JSON using Jackson (using `jackson-module-scala` for Scala)

E.G.

```java
    @PUT
    @Path("")
    @Produces(MediaType.APPLICATION_JSON)
    public JsonClassJava jsonInOut(JsonClassJava in)
    {
        in.setField2("changed");
        return in;
    }
```

```scala
    @PUT
    @Path("")
    @Produces(MediaType.APPLICATION_JSON)
    def jsonInOut(in: JsonClassScala): JsonClassScala =
    {
        in.copy(field2 = in.field2.orElse(Some("changed")))
    }
```

**NOTE:** Nulls are disallowed in the Scala deserializer, so you must use `Option` instead.

## Creating URIs

REST endpoints should provide URI links to relevant resources. The [URIInfo](https://docs.oracle.com/javaee/6/api/javax/ws/rs/core/UriInfo.html)
context object should be used to generate the base URIs to build on top of:

```java
@Path("testrest/")
@Api("Test rest")
public class TestResource {
    @Context UriInfo uriInfo;

    @GET
    public URI generateUri() {
        return uriInfo.getBaseUriBuilder().path(getClass()).path(getClass(), "methodName").build(); // returns <insturl>/api/testrest/something/
    }

    @GET
    @Path("something/")
    public String methodName()
    {
        return "something";
    }
}
```

## Batch operations

If a REST request contains multiple resources, then the successful response code should be 207, which provides status
and messages for multiple independent operations.

The response body is a list of JSON data in below structure

```json
[
  {
    "id": "2daeba28-ce4e-48d5-9de8-149be32f09c9",
    "status": 200,
    "message": "A new filter has been created. ID: 2daeba28-ce4e-48d5-9de8-149be32f09c9"
  },
  {
    "id": "2daeba28-ce4e-48d5-9de8-149be32f0929",
    "status": 400,
    "message": "Filter name cannot be empty."
  }
]
```

For each operation, the result should be represented by this structure. The Scala case class 'ApiBatchOperationResponse'
has been created for this purpose.

On the client side,
[BatchOperationResponse.ts](../../oeq-ts-rest-api/src/BatchOperationResponse.ts) has been created to
help read the data. Also, the function `groupErrorMessages` can help retrieve non-2xx status and
their messages.
