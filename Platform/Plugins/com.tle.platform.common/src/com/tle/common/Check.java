/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0, (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.tle.common;

import com.google.common.base.Preconditions;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Argument preconditions, and null-safe emptiness and equality tests, that predate commons-lang3
 * and {@link java.util.Objects}.
 *
 * <p>New code should prefer those libraries. The string checks here treat a whitespace-only string
 * as empty, unlike their namesakes in commons-lang3.
 */
public final class Check {
  /**
   * Parses the given string into a UUID.
   *
   * <p>This method is lenient regarding case sensitivity; it accepts any format parseable by {@link
   * java.util.UUID#fromString(String)}, including non-canonical uppercase UUIDs.
   *
   * @param uuid The string to parse.
   * @return The parsed UUID object.
   * @throws IllegalArgumentException If the string is null, empty, or not a valid UUID.
   */
  public static UUID checkValidUuid(String uuid) {
    try {
      return UUID.fromString(uuid);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("Invalid UUID '" + uuid + "'", e);
    }
  }

  /**
   * Checks if the string is a valid UUID.
   *
   * <p>Note: This method is lenient. It accepts any format parseable by {@link
   * java.util.UUID#fromString(String)}, including non-canonical uppercase UUIDs and short groups
   * (e.g., "A-B-C-D-E").
   *
   * @param uuid The string to check.
   * @return true if the string is a valid UUID, false otherwise.
   */
  public static boolean isValidUuid(String uuid) {
    try {
      UUID.fromString(uuid);
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  /**
   * Requires every argument to be non-null.
   *
   * @throws NullPointerException if any argument is null
   */
  public static void checkNotNull(Object... os) {
    for (Object o : os) {
      Preconditions.checkNotNull(o);
    }
  }

  /**
   * Requires every argument to have content: a string that is null, empty or only whitespace is
   * rejected, as {@link #isEmpty(String)} judges it.
   *
   * @throws IllegalArgumentException if any argument has no content
   */
  public static void checkNotEmpty(String... ss) {
    for (String s : ss) {
      if (isEmpty(s)) {
        throw new IllegalArgumentException("Argument length must be greater than zero");
      }
    }
  }

  /**
   * Requires every argument to be zero or greater, as judged by {@link Number#longValue()}, so a
   * fraction between -1 and 0 is accepted.
   *
   * @throws IllegalArgumentException if any argument is negative
   */
  public static void checkNotNegative(Number... ns) {
    for (Number n : ns) {
      if (n.longValue() < 0) {
        throw new IllegalArgumentException("Argument must be zero or greater");
      }
    }
  }

  /**
   * Returns {@code true} if the string is {@code null} or is zero length <strong>after</strong>
   * trimming, which makes this a test for "blank" rather than "empty".
   *
   * @param s a possible string to test
   * @return true if null, empty or only whitespace
   * @deprecated Use {@link org.apache.commons.lang3.StringUtils#isBlank(CharSequence)} in new code.
   *     The two differ at the edges: {@link String#trim()} treats every control character as
   *     whitespace, while {@code isBlank} uses {@link Character#isWhitespace(char)}, which also
   *     covers Unicode spaces such as U+2003 but not every control character. Migrate a call only
   *     where that difference does not matter.
   */
  @Deprecated
  public static boolean isEmpty(String s) {
    return s == null || s.trim().length() == 0;
  }

  /** Returns {@code true} if the collection is {@code null} or has no elements. */
  public static boolean isEmpty(Collection<?> s) {
    return s == null || s.isEmpty();
  }

  /** Returns {@code true} if the array is {@code null} or has no elements. */
  public static <T> boolean isEmpty(T[] s) {
    return s == null || s.length == 0;
  }

  /** Returns {@code true} if the map is {@code null} or has no entries. */
  public static boolean isEmpty(Map<?, ?> s) {
    return s == null || s.isEmpty();
  }

  /**
   * Compares two objects by their Java serialised form rather than by {@link Object#equals}. Two
   * nulls, or the same reference, are equal; a null and a non-null are not.
   *
   * <p>Both arguments must be {@link java.io.Serializable}. Objects that {@code equals} considers
   * the same can still compare unequal here if they serialise differently, for example hash-based
   * collections whose iteration order differs.
   *
   * @throws RuntimeException if either argument cannot be serialised
   */
  public static boolean bothNullOrDeepEqual(Object a, Object b) {
    if ((a == null) ^ (b == null)) {
      return false;
    } else {
      return a == b || deepEqual(a, b);
    }
  }

  private static boolean deepEqual(Object a, Object b) {
    return Arrays.equals(getSerializedForm(a), getSerializedForm(b));
  }

  private static byte[] getSerializedForm(Object o) {
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
      oos.writeObject(o);
    } catch (IOException ex) {
      throw new RuntimeException("Error serializing object", ex);
    }
    return baos.toByteArray();
  }

  /**
   * Implements {@link Object#equals} for a class that implements {@link FieldEquality}. The same
   * reference is equal; {@code null} and an object of a different runtime class are not; anything
   * else is decided by {@link FieldEquality#checkFields}.
   *
   * <pre>{@code
   * public boolean equals(Object obj) {
   *   return Check.commonEquals(this, obj);
   * }
   *
   * public boolean checkFields(SomeClass rhs) {
   *   return Objects.equals(field, rhs.field);
   * }
   * }</pre>
   */
  public static <T extends FieldEquality<T>> boolean commonEquals(T a, Object b) {
    if (a == b) {
      // Reflexitivity
      return true;
    } else if (b == null) {
      // Non-null
      return false;
    } else if (a.getClass() != b.getClass()) {
      // Symmetry
      return false;
    } else {
      @SuppressWarnings("unchecked")
      T b2 = (T) b;
      return a.checkFields(b2);
    }
  }

  /**
   * Returns a hash code for the given field values.
   *
   * @deprecated Use Arrays.hashCode() instead.
   */
  @Deprecated
  public static int getHashCode(Object... fieldValues) {
    return Arrays.hashCode(fieldValues);
  }

  private Check() {
    throw new Error("Do not invoke");
  }

  /**
   * The field-by-field comparison behind {@link Check#commonEquals}, which has already established
   * that {@code rhs} is a non-null object of the same class.
   */
  public interface FieldEquality<T> {
    boolean checkFields(T rhs);
  }
}
