package testng.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import org.scalatest.TagAnnotation;

/**
 * Annotation to mark tests that should only run with the new UI enabled. Can be applied to classes
 * or methods.
 *
 * <p>The New UI is now the only UI mode, so this annotation no longer has any effect. It is kept
 * until OEQ-3162 removes it.
 */
@TagAnnotation
@Retention(RetentionPolicy.RUNTIME)
public @interface NewUIOnly {
  boolean value() default true;
}
