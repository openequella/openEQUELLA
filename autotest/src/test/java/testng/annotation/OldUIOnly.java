package testng.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import org.scalatest.TagAnnotation;

/**
 * Annotation to mark tests that should only run with the old UI enabled. Can be applied to classes
 * or methods.
 *
 * <p>The New UI is now the only UI mode, so {@link testng.TestAnnotationTransformer} always skips
 * the TestNG tests carrying it. No ScalaTest suite carries it. OEQ-3160 deletes those tests and
 * this annotation.
 */
@TagAnnotation
@Retention(RetentionPolicy.RUNTIME)
public @interface OldUIOnly {
  boolean value() default true;
}
