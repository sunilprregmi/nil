# Backlog

Not done yet:
- Parental lock (PIN for groups) and hiding groups.
- Channel sorting (needs a stored position column so zapping order stays the same).
- Casting.
- Translations: user-facing text is still in Kotlin, not strings.xml.
- Release shrinking (R8): needs keep rules for Room, Media3 and the FFmpeg decoder, and ABI splits.
- Fuzzy search inside a provider; a stored dedupe key for the merge-duplicates query on very large playlists.
- M3U: single-quoted or unquoted attributes, tvg-id, catchup, several groups in one group-title.
- Streaming import for very large playlists; encrypted storage for URLs, headers and keys.
- Tests for the DAO queries, repository, StreamFactory and engine errors.
