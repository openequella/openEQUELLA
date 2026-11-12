package testng;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Optional;
import org.testng.IAnnotationTransformer;
import org.testng.annotations.ITestAnnotation;
import testng.annotation.OldUIOnly;

public class TestAnnotationTransformer implements IAnnotationTransformer {
  @Override
  public void transform(
      ITestAnnotation annotation, Class testClass, Constructor testConstructor, Method testMethod) {
    if (testMethod == null) {
      return;
    }

    checkRetryAnnotation(annotation, testMethod);
    checkSkipTestAnnotation(annotation, testMethod);
  }

  // Check if a method is annotated with 'RetryTest'
  private void checkRetryAnnotation(ITestAnnotation annotation, Method testMethod) {
    if (FailureRetryAnalyzer.getRetryCount(testMethod) > 1) {
      annotation.setRetryAnalyzer(FailureRetryAnalyzer.class);
    }
  }

  // Skip tests annotated with 'OldUIOnly', as the New UI is the only UI mode (OEQ-3032).
  private void checkSkipTestAnnotation(ITestAnnotation annotation, Method testMethod) {
    OldUIOnly oldUIOnly = resolveAnnotation(testMethod, OldUIOnly.class);
    if (oldUIOnly != null && oldUIOnly.value()) {
      annotation.setEnabled(false);
    }
  }

  // Read the annotation from method first, if not present, read from class.
  private static <A extends Annotation> A resolveAnnotation(
      Method testMethod, Class<A> annotationType) {
    return Optional.ofNullable(testMethod.getAnnotation(annotationType))
        .orElseGet(() -> testMethod.getDeclaringClass().getAnnotation(annotationType));
  }
}
