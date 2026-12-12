package com.rupeeflow.backend.security;
import static org.junit.jupiter.api.Assertions.*; import org.junit.jupiter.api.Test;
class TokenHashTests {
 @Test void hashesConsistentlyAndDoesNotExposeRawToken(){String hash=TokenHash.sha256("secret-value");assertEquals(64,hash.length());assertEquals(hash,TokenHash.sha256("secret-value"));assertNotEquals("secret-value",hash);}
}
