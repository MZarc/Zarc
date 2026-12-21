# The Zarc encrypted object format (version 1)

An object is a single file in the vault directory. The file name is the
object identifier in lowercase hexadecimal; the file has **no extension**.

```text
+---------------------------+  offset 0
|  header (152 bytes)       |
+---------------------------+  offset 152
|  ciphertext region        |  exactly `ciphertext_length` bytes
+---------------------------+  end of file
```

The ciphertext region is a sequence of secretstream messages. Each message is
one encrypted chunk of at most `chunk_size` plaintext bytes, plus the 17
bytes of secretstream overhead (1 tag byte + 16 authentication bytes). The
**last** message of an object carries the `TAG_FINAL` tag.

## Header

| Offset | Size | Field | Value |
|--------|------|-------|-------|
| 0 | 4 | `magic` | `"ZARC"` (0x5A 0x41 0x52 0x43) |
| 4 | 1 | `format_version` | 1 |
| 5 | 2 | `header_length` | 152 (u16, little endian) |
| 7 | 1 | `flags` | 0 |
| 8 | 4 | reserved | 0 |
| 12 | 16 | `object_id` | random; also the file name in hex |
| 28 | 1 | `envelope_algo` | 1 = XChaCha20-Poly1305-IETF |
| 29 | 1 | `stream_algo` | 1 = XChaCha20-Poly1305 secretstream |
| 30 | 2 | reserved | 0 |
| 32 | 24 | `secretstream_header` | libsodium secretstream header |
| 56 | 24 | `envelope_nonce` | XChaCha20-Poly1305 nonce of the key envelope (mutable: it changes during a key rotation) |
| 80 | 8 | `plaintext_length` | length of the original data (u64, little endian) |
| 88 | 8 | `ciphertext_length` | length of the ciphertext region (u64, little endian) |
| 96 | 4 | `chunk_size` | plaintext bytes per secretstream message (u32, little endian) |
| 100 | 4 | reserved | 0 |
| 104 | 32 | `wrapped_dek` | the data key, encrypted under the vault master key (mutable) |
| 136 | 16 | `wrapped_dek_mac` | Poly1305 tag of the key envelope (mutable) |
| 152 | - | end of header | |

All integers are little endian.

## Validation rules

A parser must reject a container when any of the following does not hold. Zarc
implements exactly these rules; there is no "best effort" parsing path.

1. the magic is exactly `"ZARC"`,
2. `format_version` is a version this build understands (currently 1),
3. `header_length` is exactly 152,
4. `flags` is 0 and every reserved field is 0,
5. `envelope_algo` and `stream_algo` are known,
6. `chunk_size` is between 1024 and 1 MiB,
7. `plaintext_length` is at most 2^48 (a sanity bound; the value is never used
   to allocate memory),
8. `ciphertext_length` equals `plaintext_length + 17 * chunk_count`, where
   `chunk_count = max(1, ceil(plaintext_length / chunk_size))`,
   and the arithmetic is checked for overflow,
9. the file contains exactly `152 + ciphertext_length` bytes; trailing data is
   rejected,
10. the file name equals the hex encoding of `object_id`.

The chunk plan is a pure function of the plaintext length and the chunk size,
so the writer and the reader always agree on the chunk boundaries:

```text
chunk_count        = plaintext_length == 0 ? 1 : ceil(plaintext_length / chunk_size)
plain_len(chunk i) = min(chunk_size, plaintext_length - i * chunk_size)
cipher_len(chunk i)= plain_len(chunk i) + 17
```

An empty object therefore still has exactly one (empty) secretstream message,
so that "the stream was completed" is always an authenticated property.

## Authentication

Two independent authentications cover every object.

**Stream authentication.** Every secretstream message is pushed and pulled
with the same associated data:

```text
stream_aad = "zarc.stream.v1" || header[0..56] || header[80..104]
```

`header[0..56]` covers the magic, the version, the object id, the algorithm
ids and the secretstream header; `header[80..104]` covers the plaintext
length, the ciphertext length and the chunk size. Changing any of them
invalidates the authentication of every chunk.

The three *mutable* fields - the envelope nonce (`header[56..80]`), the
wrapped data key (`header[104..136]`) and its tag (`header[136..152]`) - are
deliberately **not** covered by the stream associated data: they change when
the vault master key is rotated or when an object is re-encrypted, and the
content stream has to survive that. They are covered by the envelope
associated data instead, which authenticates them together with the object
id, so they still cannot be tampered with.

**Envelope authentication.** The data key is wrapped with
XChaCha20-Poly1305-IETF under the vault master key with the associated data:

```text
envelope_aad = "zarc.dek.v1" || header[0..104]
```

`header[0..104]` is every header byte up to (but excluding) the wrapped key
itself. It therefore binds the key envelope to the object id, the format
version, the algorithm ids, the secretstream header, the nonce and the
declared lengths. Moving a valid envelope to another object does not make it
valid in the wrong context, because the associated data changes.

The order of operations during encryption is:

1. generate the object id, the data key and the envelope nonce,
2. compute the lengths from the plaintext length and the chunk size,
3. build the header (the wrapped key fields are still empty),
4. derive `envelope_aad` from the header and wrap the data key,
5. write the wrapped key into the header,
6. derive `stream_aad` from the header and encrypt the content.

Step 3 and 4 are safe because `envelope_aad` does not cover the wrapped key
bytes; step 5 and 6 are safe because the stream associated data only covers
the immutable fields, which step 5 does not change.

## What the format does *not* contain

The header deliberately contains **no descriptive metadata**:

* no original file name,
* no MIME type or media type,
* no image dimensions, no EXIF, no GPS data,
* no capture timestamp,
* no album name or user chosen label,
* no thumbnail, no colour information, no file size of the original beyond
  the length that is structurally required.

The only information an attacker can read from a vault file is:

* that it is a Zarc object (`"ZARC"` magic),
* the format version,
* the object id (which is the file name),
* the plaintext length (rounded up to the chunk size),
* the number of objects.

This is metadata leakage, and it is **not** zero. See the leakage section
below.

## Metadata leakage analysis

**What leaks.**

* *Existence and count.* The number of objects is visible to anyone who can
  list the vault directory.
* *Size.* `plaintext_length` is stored in the clear. The exact plaintext
  length of every object is therefore readable by anyone with the file.
* *Structure.* `chunk_size` and the chunk count are visible, so the number of
  secretstream messages is known.
* *The format marker.* `"ZARC"` identifies the file as a Zarc object. It does
  not reveal the original media format.
* *Timing and access patterns.* When a file is opened, read or decrypted is
  observable to the system and to anyone with access to the device.
* *Storage usage.* The total space used by the vault is visible.

**What does not leak.**

* The file name is a random 128-bit identifier, not a hint about the content.
* The first bytes of the file are the header, not the magic bytes of a JPEG,
  PNG, WebP or MP4 stream, so a media scanner or a "file type" probe does not
  recognise the object as media.
* The content is encrypted with a stream cipher and an AEAD, so no
  statistical structure of the plaintext is recoverable from the ciphertext
  beyond its length.
* The presence of the plaintext inside the vault was checked by the tests:
  the plaintext marker never appears in a stored object.

**Explicitly not claimed.**

* Zarc does **not** claim that the existence of encrypted data is
  undetectable. The `"ZARC"` marker, the object count, the sizes and the
  timing are all observable.
* Zarc does **not** hide the plaintext length. A padding scheme that hides
  the length would leak its padding oracle instead; that is a design
  decision for a future version and is documented as an open item in
  `docs/THREAT_MODEL.md`.

## Forward compatibility

* `format_version` is checked before anything else is interpreted.
* `header_length` is stored in the header, so a future version may extend
  the header. A parser that does not know the length rejects the object
  instead of misinterpreting it.
* Unknown algorithm ids are rejected explicitly.
* The object id, the nonce and the secretstream header have fixed sizes that
  are dictated by the primitives and cannot change without a new version.

## Worked example

An object of 150 000 bytes with a chunk size of 65 536:

```text
plaintext_length  = 150000
chunk_count       = ceil(150000 / 65536) = 3
chunk plaintexts  = 65536, 65536, 18928
ciphertext_length = 150000 + 3 * 17 = 150051
file size         = 152 + 150051 = 150203
```

---

# The Zarc backup container (version 1)

A backup is one file the user owns, written through the Storage Access
Framework to a destination they pick. It exists because the vault itself
lives in `noBackupFilesDir`, which is deleted with the app on uninstall or on
"clear app data": the only way out of that is a copy outside the sandbox.

```text
+---------------------------+  offset 0
|  magic "ZCBK1" (5 bytes)  |
|  u8 format version (1)    |
|  u8 reserved (0)          |
+---------------------------+
|  entry                    |  repeated until the end of the file
|    u16 name length        |
|    utf-8 name             |
|    u64 payload length     |
|    payload bytes          |
+---------------------------+
```

## Members

| Name | Contents |
| :--- | :--- |
| `manifest.blob` | JSON description (creation time, item counts, app version), sealed with the vault master key |
| `keys/vmk.zarc` | the vault master key, wrapped with an Argon2id key derived from the backup passphrase (the recovery envelope format) |
| `keys/vmk.witness` | proves that the unwrapped key really is the vault master key |
| `keys/private.zarc` | the private subkey, wrapped with the same passphrase; only present while the private area is unlocked at backup time |
| `keys/zrc.zarc` | legacy per-device container key for `.zrc` files created by older builds, when one exists, wrapped with the same passphrase; current `.zrc` files use the portable app-wide key described under "The `.zrc` container" below |
| `vault/**` | the encrypted objects, the sealed index, the sealed thumbnails and both recycle bins, byte for byte as they sit in the vault |

## What the container deliberately leaves out

* `private/gate.bin` — the biometric gate is bound to one device's Keystore
  key; a restore creates a new one instead of carrying the old one.
* `keys/vmk.wrapped`, `keys/vmk.next` — the Keystore wrapped master key and
  the staged rotation key are device bound as well.

## Restore ordering

A restore never edits the live vault before the backup has proven itself:

1. the whole file is staged into the app sandbox and every member name is
   checked to stay inside the backup (no absolute paths, no `..`),
2. the backup passphrase unwraps `keys/vmk.zarc`; the witness verifies the
   key, so a wrong passphrase fails here,
3. `keys/private.zarc` (when present) is unwrapped and proven against the
   staged private index,
4. the user confirms the replacement, seeing the manifest summary first,
5. only then are the live vault and its key material erased, the staged
   material is moved in, the recovered master key is bound to this device's
   Keystore key, and the private subkey is wrapped behind one fresh biometric
   authentication.

## Write-time guarantees

A backup is written in three steps, because a damaged backup is worse than a
missing one:

1. the frames are built in the app sandbox;
2. the finished file is read back and its frames are walked end to end
   (each member must be present in full and tile the file exactly);
3. only then is the file copied to the destination the user chose, and the
   destination is read back and walked once more.

Each vault file is snapshotted before it is framed: taking the length and the
bytes of a live vault file in two steps is a race with anything that writes
the vault, and a container that is off by one byte is unusable at restore
time.

---

# The `.zrc` container (version 1)

A `.zrc` file holds **one media item** — an image or video — sealed as an
authenticated container. It is not a disguised archive: its first bytes are
`ZRC1`, not a JPEG/PNG/MP4 signature, so no gallery, viewer, or media scanner
recognises it as media. Zarc opens it with one tap.

```text
+--------------------------------+ offset 0
| magic "ZRC1" (4 bytes)         |
| u32 meta_length (big endian)   |
| sealed metadata                | meta_length bytes
| u32 media_length (big endian)  |
| sealed media                   | media_length bytes
+--------------------------------+ end of file
```

Both length fields are unsigned and big endian. The two sealed members are
independent and each carries its own random nonce.

## Sealed blob member

The metadata and media members use the Rust core blob seal
(`zarc_core::keywrap::seal_blob` / `open_blob`):

```text
u8 version (1) | nonce (24 bytes) | ciphertext | Poly1305 tag (16 bytes)
```

The cipher is XChaCha20-Poly1305-IETF with the associated data
`zarc.blob.v1`, a fresh 24-byte CSPRNG nonce per seal, and the 32-byte `.zrc`
container key. Authentication is verified over the version byte, nonce,
ciphertext, and tag; a wrong key, a flipped bit, or a truncated member fails
closed and yields no plaintext.

The metadata member is UTF-8 JSON:

```json
{
  "name": "beach_sunset.jpg",
  "mime": "image/jpeg",
  "size": 3450210,
  "created": 1730100000000
}
```

The media member is the original file's exact bytes. Creating a `.zrc` does
not transcode or alter the media; viewing, thumbnail extraction, and video
playback decrypt a copy privately and dispose of it.

## Key and portability

The `.zrc` key is a 32-byte application-wide container key:

```text
key = SHA-256(UTF-8("zarc.v1.zrc.container.secret"))
```

It is deliberately **not** the vault master key and **not** bound to a device
Keystore. That is what makes a `.zrc` file portable: the same file opens in
any Zarc install on any device, without a passphrase, and cannot be tied to
the originating phone. A vault key rotation does not orphan `.zrc` files.

> **Trust boundary.** This is an application secret, not a user secret. It
> keeps other apps, galleries, scanners, and cloud services from reading the
> container, but anyone who extracts the secret from the APK can decrypt a
> `.zrc` file. For confidentiality that depends on a user-held passphrase, use
> the vault or the Disguised Polyglot Archive engine above. See
> `SECURITY.md` for the full threat model.

## Naming and limits

* Container names are generated chronologically as
  `zarc_ddmmyyyyhhmmss.zrc` (with a numeric suffix when several are created in
  the same second). The filename contains no original extension or media
  type; the real name and MIME type live inside the sealed metadata.
* Each member is sealed as **one AEAD message**. The practical media limit is
  therefore about 1.8 GB (`Int.MAX_VALUE - 1 MiB`); larger items should stay
  in the chunked vault/archive format.
* The two length prefixes reveal the approximate sizes of the metadata and
  media members. They reveal nothing about the media's content or type.
* Rotate/flip edits that are saved re-encode the transformed media, re-seal
  both members, and overwrite the container in place. Discarding edits leaves
  the file untouched.

## The album document (app-private storage)

The File Explorer keeps its organisation — albums, favourites, covers — in one
JSON document **per granted folder**, inside the app's private storage
(`noBackupFilesDir/zrc_albums/`), created when the first album is:

```json
{"albums":[{"id":"zrc_album_1700000000000","name":"Trips",
            "cover":"<container uri>",
            "members":["<container uri>", "..."],
            "favorites":["<container uri>", "..."]}]}
```

The file name is `albums_<sha-256 of the folder's tree uri>.json`, so re-granting
the same folder keeps its albums, two folders can never collide onto one
another's organisation, and no uri-derived character (`:`, `/`, `%`) can break
the file name.

* **Why the sandbox, and not the folder.** Older builds kept a hidden
  `.zarc_albums.json` inside the granted folder. A shared folder is reachable
  by junk cleaners, file managers, folder sync and the user's own file
  manager — deleting that one file deleted every album with it, which was
  observed in the field. The organisation now lives where the vault's sealed
  catalog lives: private to the app, out of cleaner reach, and the shared
  folder holds `.zrc` containers only.
* **Migration.** On first access after the update, a legacy folder document
  (any file whose name starts with `.zarc_albums` — providers may append the
  mime extension, and a retry may leave suffixed duplicates, so the lookup
  takes the newest match) is parsed, written into the sandbox, **read back
  and verified to parse to the same albums**, and only then deleted from the
  folder. A failed or partial write leaves the legacy document untouched as
  the source of truth. An exact-name lookup in the old design is what once
  made every album invisible: the file existed, the lookup missed it, and the
  list came back empty.
* **Scope.** File-manager metadata only: album names, the URIs of the
  containers they group, favourited containers, and an optional cover. It
  never contains media bytes and never duplicates the sealed metadata — the
  real name and MIME type stay inside each container. The container URIs it
  references point at the chronological `zarc_ddmmyyyyhhmmss.zrc` files above.
* **Not sealed, deliberately.** The document is protected by the app sandbox
  rather than by AEAD. It reveals only which containers the user grouped
  together and what they named the groups — never media content. Sealing it
  would add no protection the sandbox does not already give against the
  threats that matter here (cleaners, other apps, sync).
* **The honest limit.** The organisation travels with the app, not with the
  folder: clearing Zarc's app data removes it exactly as it removes the vault
  itself, and copying `.zrc` files to another phone carries the media but not
  the grouping.
* **Defensive parsing.** A missing key, a wrong type, a malformed entry, or a
  truncated write yields the albums the document can still describe — never
  an empty list, never a crash. Entries without an id or a name are skipped;
  blank URIs are dropped. The parser and the serializer are one pure object
  (`ZrcAlbumDocument`) with JVM unit tests covering the round trip, every
  malformed shape above, and the sandbox key derivation.
* **Lifecycle.** Deleting a container removes it from every album and from the
  favourites list; deleting an album never touches the containers inside. The
  system albums *Recents* and *Favourites* are computed live and are not
  stored as entries — only the favourites marks live in the document.
