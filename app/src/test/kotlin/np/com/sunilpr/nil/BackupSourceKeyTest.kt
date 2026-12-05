package np.com.sunilpr.nil

import np.com.sunilpr.nil.data.Backup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BackupSourceKeyTest {
  @Test fun ignoresSpacesAndHostCase() {
    assertEquals(Backup.sourceKey("http://example.com/a.m3u"), Backup.sourceKey(" HTTP://Example.COM/a.m3u "))
  }

  @Test fun keepsPathQueryAndLoginCase() {
    assertNotEquals(Backup.sourceKey("http://example.com/A.m3u"), Backup.sourceKey("http://example.com/a.m3u"))
    assertNotEquals(Backup.sourceKey("http://example.com/p?token=A"), Backup.sourceKey("http://example.com/p?token=a"))
    assertNotEquals(Backup.sourceKey("http://User@example.com/p"), Backup.sourceKey("http://user@example.com/p"))
  }
}
