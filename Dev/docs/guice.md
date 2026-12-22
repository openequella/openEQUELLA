# Guice dependency injection

[Guice](https://github.com/google/guice) (pronounced 'juice') is Google's lightweight dependency
injection framework. openEQUELLA is on Guice 6.0.0 - see `Source/Server/equellaserver/build.sbt` for
the version actually in use.

Rather than explain Guice itself, this document will describe the openEQUELLA extensions and
give a simple tutorial on usage.

- Injector per JPF Plugin
- Classpath scanning for registering instances/classes
- Helper classes for looking up JPF extensions via Injector
- Binding config options from config properties files
- DB transactions and security

# Injector per JPF Plugin

Each JPF plugin can have it's own Guice `Injector` which in turn can look up bindings from
dependent JPF plugins. In order to have an `Injector` created for your plugin you must put
an extension into your `plugin-jpf.xml`:

```xml
<plugin id="mypluginid" version="1">
  <requires>
    <import plugin-id="com.tle.core.guice" />
    <import plugin-id="some.other.plugin" />
    <!-- other imports -->
  </requires>

  <extension plugin-id="com.tle.core.guice" point-id="module" id="guiceModules">
     <parameter id="class" value="myplugin.MyGuiceModule" />
     <!-- Add as many Guice modules as you'd like -->
  </extension>
</plugin>
```

The class `myplugin.MyGuiceModule` should extend `com.google.inject.Module`.
You don't necessarily need to create a `Module` however, as it's possible that you can
use the **Classpath scanning** feature to create your bindings. There are also a set of
openEQUELLA specific Guice Modules which are useful to add depending on what your Plugin will do.

Also note that for any `@Inject` lookups in your plugin which can't be found, dependent plugins
(`some.other.plugin` in the example) will be used to lookup the binding.

Generally you won't need to interact directly with the `Injector` itself as your
classes will normally be instantiated by Guice itself and @Inject dependent instances,
however if you do need that level of access, `PluginService.getBeanLocator(String pluginId)` gives
you a `PluginBeanLocator` for an arbitrary plugin, from which beans can be looked up by name or by
type. The `Injector` itself is not exposed.

# Classpath scanning

A standard use case for Guice is to create a Service interface which has it's implementation bound
using Guice. For example:

```java
public interface MyService
{
	String doSomething();
}

public class MyServiceImpl implements MyService
{
	public String doSomething()
	{
		return "I did something";
	}
}

public class MyClient
{
	private final MyService myService;

	@Inject
	public MyClient(MyService myService)
	{
		this.myService = myService;
	}

	public void run()
	{
		System.out.println(myService.doSomething());
	}
}

public class MyClientModule extends AbstractModule
{
	protected void configure()
  {
		bind(MyService.class).to(MyServiceImpl.class);
	}
}
```

This is a good pattern to follow but 99% of the time you will want to bind `MyService` to `MyServiceImpl`.
Probably the only time you would want to not do that is if you were creating a Unit test and wanted to mock the service to something else. So to save you the effort of doing the `bind` line, openEQUELLA has implemented scanning for the
`@com.tle.core.guice.Bind` annotation which can handle the very common case for you:

```java
@Bind(MyService.class)
public class MyServiceImpl implements MyService
{
	...
}
```

So in this case you no longer need the `MyClientModule` at all as it would be empty.

If you leave out the `(MyService.class)` of the @Bind annotation, the binding will be for just the actual class itself. So the equivalent of `@Bind(MyServiceImpl.class)`.

# Injection style

Guice will inject into a constructor, a setter or a field. They are not equivalent, and new code
should use them in this order of preference:

1. **Constructor injection** - the default for new code. Dependencies are explicit in the signature,
   the object cannot exist in a half-built state, and the fields can be `final`. Most importantly, a
   unit test can construct the class directly with mocks and never involve Guice at all.
2. **Setter injection** - the fallback, for the cases constructor injection can't express: a
   genuinely optional dependency, or a circular one that has to be broken somewhere.
3. **Field injection** - avoid in new code.

Field injection is what most of the older code does:

```java
@Inject
private MyService myService;
```

It is terse, but the dependency is invisible from outside the class and the field can only be
populated by Guice or by reflection. That makes the class awkward to unit test - you end up
standing up an injector, or reaching for reflection, to do what a constructor argument would have
given you for free. Since cheap unit tests are what keeps the base of the testing triangle wide,
this matters more than the few lines it saves.

You will meet a lot of field injection while working in this codebase. Leave it where you find it
unless you are already changing that class; when you are, moving it to the constructor is a
worthwhile tidy-up.

# Plugin Extension Tracker

If a JPF extension point has an associated `interface`/`base class` which the extensions must implement,
the easiest way to instantiate/query those extensions is by using the helper class `com.tle.core.plugins.PluginTracker`.

The `PluginTracker` is responsible for keeping track of all connected extensions and gives you methods to:

- Enumerate extensions - `List<Extension> getExtensions()`
- Instantiate and cache a particular extension "bean" - `T getBeanByExtension(Extension extension)`
- Get all of the extension beans at once - `List<T> getBeanList()`

The `PluginTracker` can be instantiated directly with `new` but the best way to use it is to bind an instance with a guice module. Given the following extension point declaration and interface class:

```xml
<plugin id="my.welcome.plugin" version="1">
  <extension-point id="myextensionpoint">
    <parameter-def id="bean" multiplicity="one" type="string" />
  </extension-point>
</plugin>
```

```java
public interface MyExtensionPoint
{
	String welcomeText();
}
```

You can create a service which can lookup the extensions by `@Inject`ing a `PluginTracker` instance:

```java
@Bind
public class MyWelcomeService
{
	private final PluginTracker<MyExtensionPoint> extensionTracker;

	@Inject
	public MyWelcomeService(PluginTracker<MyExtensionPoint> extensionTracker)
	{
		this.extensionTracker = extensionTracker;
	}

	public String getWelcomeMessage()
	{
		List<String> welcomes = extensionTracker.getBeanList().stream()
		    .map(w -> w.welcomeText()).collect(Collectors.toList());
		return String.join(", ", welcomes);
	}
}
```

In order to bind the `PluginTracker` you need to create and register a
guice module which extends `PluginTrackerModule`:

```java
public class ExtensionTrackers extends PluginTrackerModule
{
	@Override
	protected String getPluginId()
	{
		return "my.welcome.plugin";
	}

	@Override
	protected void configure()
	{
		bindTracker(MyExtensionPoint.class, "myextensionpoint", "bean");
	}
}
```

In order to implement the extension you can simply create your implementing class(es):

```java
package hello.world;

@Bind
public class HelloWorldGuice implements MyExtensionPoint
{
	private final SomeService service;

	@Inject
	public HelloWorldGuice(SomeService service)
	{
		this.service = service;
	}

	@Override
	public String welcomeText()
	{
		return "Hello World";
	}
}
```

```java
package willkommen;

public class Willkommen implements MyExtensionPoint
{
	@Override
	public String welcomeText()
	{
		return "Willkommen";
	}
}
```

And ensure your `plugin-jpf.xml` has an entry for the extension:

```xml
<plugin id="myhelloworld" version="1">
  <requires>
    <import plugin-id="com.tle.core.guice" />
    <import plugin-id="my.welcome.plugin" />
    <!-- other imports -->
  </requires>

  <extension plugin-id="com.tle.core.guice" point-id="module" id="guiceModules"/>

  <extension plugin-id="my.welcome.plugin" point-id="myextensionpoint" id="helloworld">
    <parameter id="bean" value="bean:hello.world.HelloWorldGuice" />
  </extension>

  <extension plugin-id="my.welcome.plugin" point-id="myextensionpoint" id="willkommen">
    <parameter id="bean" value="willkommen.Willkommen" />
  </extension>
</plugin>
```

Please note that the "helloworld" extension "bean" parameter has it's value
prefixed with "`bean:`" which means that the extension instance should be
retrieved from the Guice Injector for the plugin. If you don't include "`bean:`",
an instance will be created by Reflection using the given classes no arg constructor.

**NOTE**

In general the JPF Guice integration should be for legacy code or for genuine extensions which Third Parties
might want to extend. If the extension interface should only be exposed to the core then it is much better to
generate the list of extensions in code as it's more type safe. For example it would be better
to create a class which tracked the `MyExtensionPoint`:

```java
@Bind
@Singleton
public class MyExtensions
{
    private final HelloWorldGuice helloWorld;

    private final Willkommen willkommen = new Willkommen();

    @Inject
    public MyExtensions(HelloWorldGuice helloWorld)
    {
        this.helloWorld = helloWorld;
    }

    public List<MyExtensionPoint> getGreeters()
    {
    	return Arrays.asList(helloWorld, willkommen);
    }
}
```

# Binding server config properties

Server level configuration properties can be retrieved by guice created instances by extending
some pre-defined `Module` classes. In order to retrieve settings from the `"mandatory-config.properties"`
you can extend `com.tle.core.config.guice.MandatoryConfigModule`, for `"optional-config.properties"` use
`com.tle.core.config.guice.OptionalConfigModule`. Both extend `PropertiesModule`, which is where the
methods for binding primitive values to named instances live - `bindInt()`, `bindLong()` and
`bindBoolean()`.

```java
public class MyServerConfig extends OptionalConfigModule
{
	public void configure()
	{
		bindInt("my.number.property", -1);
	}
}

@Bind
@Singleton
public class MyGuiceService
{
	private final int configuredNumber;

	@Inject
	public MyGuiceService(@Named("my.number.property") int configuredNumber)
	{
		this.configuredNumber = configuredNumber;
	}
}
```

learningedge-config/optional-config.properties:

```properties
my.number.property = 100
```

# AOP based transactions and security

Guice can handle AOP by scanning for annotations on methods/classes and openEQUELLA uses
those facilities for DB transactions and security.

For DB transactions, openEQUELLA supports the Spring `@Transactional` annotation which is required
in order to make writes persist to the DB as by default the DB access is read-only. To include
support for this you must include `com.tle.core.hibernate.guice.TransactionModule`.

To secure your services, you can add security annotations such as `@SecureOnCall` and `@SecureReturn`
which can be used to prevent access or filter the results of a method. To use these you must include
`com.tle.core.security.guice.SecurityModule`. There are quite a few security annotations (~8) and
their usage is out of scope for this particular document.

The common case for Java services is that you need support for both DB transactions and Security annotations,
so there is a handy module which installs both modules together, `com.tle.core.services.guice.ServicesModule`.

# LegacyGuice

**Don't use LegacyGuice in new code.** It is a transitional device, it is on its way out, and the
goal is to remove it entirely. This section exists so you recognise it, not so you reach for it.

[LegacyGuice](../../Source/Plugins/Core/com.equella.core/src/com/tle/legacy/LegacyGuice.java) is a
Guice module whose members are `@Inject public static` fields. That makes every service it lists
reachable from anywhere as `LegacyGuice.someService`, with no declared dependency and no injection
at the call site. It exists because a lot of code - Scala `object`s, Sections classes, and other
statically-reached code - was never built to be constructed by Guice, and this was the cheapest way
to give it access to services.

The problems are the usual ones for a global service locator, and they are the same problems
described under [Injection style](#injection-style), only worse: a class that calls
`LegacyGuice.someService` declares nothing about what it depends on, so you cannot tell from its
signature what it touches, and you cannot unit test it without standing up the static state that the
whole application shares.

So:

- New code gets its dependencies through the constructor. If a class can't be constructed by Guice
  yet, that is the thing to fix.
- When you are already changing code that reaches through `LegacyGuice`, moving it onto real
  injection is a worthwhile tidy-up - each one shrinks the list.
- Removing an entry from `LegacyGuice` altogether, once nothing references it, is a genuine
  improvement and not merely cosmetic.

You will still meet it constantly. It is the mechanism behind convenience wrappers such as
[ACLChecks](../../Source/Plugins/Core/com.equella.core/scalasrc/com/tle/core/security/ACLChecks.scala),
and the `legacyGuiceApiClasses` list in [REST endpoint creation](restendpoint.md) marks the REST
resources still on this path.
