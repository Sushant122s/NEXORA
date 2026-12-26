# NEXORA Native `.so` SBOM & ELF Security Audit (`arm64-v8a`)

- **Libraries scanned:** `80`
- **Total size:** `138,049,056` bytes (`131.7 MB`)
- **RELRO:** Full `80` · Partial `0` · None `0`
- **Executable stack (`GNU_STACK E`):** `0`
- **16 KB page alignment (`>=0x4000`):** `80/80` OK · `0` aligned `<16 KB` (`0x1000`)
- **`RPATH`/`RUNPATH` entries:** `80` — all strictly `$ORIGIN` (`0` non-`$ORIGIN` / absolute paths)
- **`TEXTREL` entries:** `0`
- **CVE database match:** `NOT RUN` *(offline scan; requires external feed such as OSV-Scanner / Trivy + upstream version verification)*

> **NOTE — RUNPATH verified:** Every library uses `RUNPATH=[$ORIGIN]` exclusively for sibling FFmpeg/codec loading; no hardcoded host or world-writable paths detected.

## Per-Library Inventory & Hardening Table

| File | Bytes | SHA-256 (prefix) | SONAME | RELRO | NX | LOAD Align | 16KB |
|---|---:|---|---|---|---|---|---|
| `libacf_ffmpeg.so` | 861,017 | `f45fa8b3cd3b6fa6` | `-` | FULL | NX | `0x4000` | OK |
| `libacf_ffprobe.so` | 594,569 | `29441c643786228c` | `-` | FULL | NX | `0x4000` | OK |
| `libacf_libOpenCL_so.so` | 200,129 | `5442626453c24ce0` | `libacf_libOpenCL_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libSvtAv1Enc_so.so` | 3,933,777 | `6bb65f5ecb4b061d` | `libacf_libSvtAv1Enc_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libandroid_posix_semaphore_so.so` | 66,457 | `28a25ada3285df61` | `libacf_libandroid_posix_semaphore_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libandroid_so.so` | 72,089 | `e7c23d3c7090e9fc` | `libacf_libandroid_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libaom_so.so` | 6,817,897 | `eca5accf3ee27663` | `libacf_libaom_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libass_so.so` | 528,057 | `93b470253f4676fe` | `libacf_libass_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libavcodec_so_62.so` | 15,353,377 | `c38e1c164e2065fa` | `libacf_libavcodec_so_62.so` | FULL | NX | `0x4000` | OK |
| `libacf_libavdevice_so_62.so` | 329,737 | `30d1ae99cab6d5ce` | `libacf_libavdevice_so_62.so` | FULL | NX | `0x4000` | OK |
| `libacf_libavfilter_so_11.so` | 5,848,393 | `376a8e34cd99f5fa` | `libacf_libavfilter_so_11.so` | FULL | NX | `0x4000` | OK |
| `libacf_libavformat_so_62.so` | 3,620,769 | `cdbb6c319063afb6` | `libacf_libavformat_so_62.so` | FULL | NX | `0x4000` | OK |
| `libacf_libavutil_so_60.so` | 1,062,785 | `f9bde28ce87ca5af` | `libacf_libavutil_so_60.so` | FULL | NX | `0x4000` | OK |
| `libacf_libbluray_so_3.so` | 526,977 | `b1c9845fde667916` | `libacf_libbluray_so_3.so` | FULL | NX | `0x4000` | OK |
| `libacf_libbrotlicommon_so.so` | 197,225 | `daac3cb9d006da14` | `libacf_libbrotlicommon_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libbrotlidec_so.so` | 132,681 | `8f3dd6ef6ec84897` | `libacf_libbrotlidec_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libbs2b_so.so` | 134,329 | `6ff55e2d933cf508` | `libacf_libbs2b_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libbz2_so_1_0.so` | 66,537 | `a1f97753dc87e4a8` | `libacf_libbz2_so_1_0.so` | FULL | NX | `0x4000` | OK |
| `libacf_libc___shared_so.so` | 1,691,681 | `789f9c417b9a9dec` | `libacf_libc___shared_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libcrypto_so_3.so` | 4,779,281 | `190dcac97bdee8f4` | `libacf_libcrypto_so_3.so` | FULL | NX | `0x4000` | OK |
| `libacf_libdav1d_so.so` | 787,593 | `3d8b3b46f61f0f5d` | `libacf_libdav1d_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libexpat_so_1.so` | 198,857 | `82a3d1caa0926d5b` | `libacf_libexpat_so_1.so` | FULL | NX | `0x4000` | OK |
| `libacf_libfftw3_so.so` | 734,585 | `64cac2f1a7fcac7d` | `libacf_libfftw3_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libfontconfig_so.so` | 464,713 | `8131ff7b53551e9a` | `libacf_libfontconfig_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libfreetype_so.so` | 922,849 | `15ab8c1a071000ac` | `libacf_libfreetype_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libfribidi_so.so` | 132,649 | `1bae15ed08f1be75` | `libacf_libfribidi_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libglib_2_0_so_0.so` | 1,549,945 | `f6f1dd2d8637476d` | `libacf_libglib_2_0_so_0.so` | FULL | NX | `0x4000` | OK |
| `libacf_libglslang_default_resource_limits_so.so` | 133,713 | `20945e8ed4118a61` | `libacf_libglslang_default_resource_limits_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libglslang_so.so` | 8,277,665 | `8f0374454984566b` | `libacf_libglslang_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libgme_so.so` | 460,385 | `fb1f4cb564c70cb9` | `libacf_libgme_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libgraphite2_so.so` | 283,257 | `5ff2866d9023cf46` | `libacf_libgraphite2_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libharfbuzz_so.so` | 1,327,425 | `15d3b315abf59c7e` | `libacf_libharfbuzz_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libiconv_so.so` | 1,114,649 | `bdb8e74c3e542061` | `libacf_libiconv_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libicudata_so_78.so` | 33,161,361 | `08d8f1c43f7ee922` | `libacf_libicudata_so_78.so` | FULL | NX | `0x4000` | OK |
| `libacf_libicuuc_so_78.so` | 2,611,273 | `d1fc8201d79faf72` | `libacf_libicuuc_so_78.so` | FULL | NX | `0x4000` | OK |
| `libacf_liblcms2_so.so` | 401,745 | `d51b587f3a596288` | `libacf_liblcms2_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_liblzma_so_5.so` | 199,769 | `fe827ea80ca8f08d` | `libacf_liblzma_so_5.so` | FULL | NX | `0x4000` | OK |
| `libacf_libmediandk_so.so` | 70,129 | `be45a58a457024f8` | `libacf_libmediandk_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libmp3lame_so.so` | 267,633 | `4f75c0c23b8ed304` | `libacf_libmp3lame_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libmpg123_so.so` | 265,569 | `007aa3864e111ff9` | `libacf_libmpg123_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libmysofa_so.so` | 200,793 | `d3ebd92db0feab0e` | `libacf_libmysofa_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libogg_so.so` | 67,089 | `57a701e51e5644cf` | `libacf_libogg_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libopencore_amrnb_so.so` | 197,121 | `209bfa7c50a68f8b` | `libacf_libopencore_amrnb_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libopencore_amrwb_so.so` | 131,465 | `0ddef1732bb5960c` | `libacf_libopencore_amrwb_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libopenmpt_so.so` | 1,925,249 | `b36bdd6cb1caf1bf` | `libacf_libopenmpt_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libopus_so.so` | 330,353 | `a71adbf3e78ef504` | `libacf_libopus_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libpcre2_8_so.so` | 526,857 | `b9e563b8383464a5` | `libacf_libpcre2_8_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libplacebo_so.so` | 1,258,577 | `c94c4bc62c8bd07e` | `libacf_libplacebo_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libpng16_so.so` | 274,817 | `d9abd3a1c2dea3dd` | `libacf_libpng16_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_librav1e_so.so` | 2,295,481 | `49c6a08c98862aae` | `libacf_librav1e_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_librubberband_so.so` | 927,481 | `579c13651d0fd543` | `libacf_librubberband_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libsamplerate_so.so` | 1,508,057 | `98b57aea22cfa1a4` | `libacf_libsamplerate_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libsharpyuv_so.so` | 66,097 | `b036d0657926ff39` | `libacf_libsharpyuv_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libsodium_so.so` | 352,257 | `a09c674c5100d65d` | `libacf_libsodium_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libsoxr_so.so` | 1,019,465 | `402b4732f4ff150a` | `libacf_libsoxr_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libsrt_so.so` | 1,181,801 | `353f8ed12663b35a` | `libacf_libsrt_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libssh_so.so` | 811,057 | `c529e660040b8bc4` | `libacf_libssh_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libssl_so_3.so` | 970,873 | `f35e377f8afa5848` | `libacf_libssl_so_3.so` | FULL | NX | `0x4000` | OK |
| `libacf_libswresample_so_6.so` | 263,561 | `d2ef311679ce4a2f` | `libacf_libswresample_so_6.so` | FULL | NX | `0x4000` | OK |
| `libacf_libswscale_so_9.so` | 1,444,769 | `bbb2037fd03bdbb3` | `libacf_libswscale_so_9.so` | FULL | NX | `0x4000` | OK |
| `libacf_libtheoradec_so.so` | 66,729 | `5c51656c10b14738` | `libacf_libtheoradec_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libtheoraenc_so.so` | 198,193 | `3d0ba76af8969838` | `libacf_libtheoraenc_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libudfread_so_3.so` | 66,417 | `a20ea16e302623a6` | `libacf_libudfread_so_3.so` | FULL | NX | `0x4000` | OK |
| `libacf_libvidstab_so.so` | 956,777 | `1842baefbec78e68` | `libacf_libvidstab_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libvmaf_so.so` | 1,007,809 | `fb0a59bf06f9165b` | `libacf_libvmaf_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libvo_amrwbenc_so_0.so` | 131,481 | `5d29e535a31b481e` | `libacf_libvo_amrwbenc_so_0.so` | FULL | NX | `0x4000` | OK |
| `libacf_libvorbis_so.so` | 268,513 | `e08c62039cef8e9f` | `libacf_libvorbis_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libvorbisenc_so.so` | 786,833 | `58a5ef597601b29b` | `libacf_libvorbisenc_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libvorbisfile_so.so` | 198,201 | `7350557b01e2e773` | `libacf_libvorbisfile_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libvpx_so_12.so` | 2,229,929 | `e2b2c6c9a49c467d` | `libacf_libvpx_so_12.so` | FULL | NX | `0x4000` | OK |
| `libacf_libvulkan_so.so` | 662,801 | `789e83528f0e1651` | `libacf_libvulkan_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libwebp_so.so` | 594,657 | `a0e3afb0dcd6c40f` | `libacf_libwebp_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libwebpmux_so.so` | 133,809 | `ad72322f3a4170d9` | `libacf_libwebpmux_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libx264_so_164.so` | 1,260,361 | `7cf68becb9197ad4` | `libacf_libx264_so_164.so` | FULL | NX | `0x4000` | OK |
| `libacf_libx265_so.so` | 10,491,257 | `68d855e27f163c9b` | `libacf_libx265_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libxml2_so_16.so` | 1,406,689 | `fabe418dfdafbecf` | `libacf_libxml2_so_16.so` | FULL | NX | `0x4000` | OK |
| `libacf_libxvidcore_so_4.so` | 393,945 | `3d76d52cad6098bc` | `libacf_libxvidcore_so_4.so` | FULL | NX | `0x4000` | OK |
| `libacf_libz_so_1.so` | 132,833 | `f360a932016891d3` | `libacf_libz_so_1.so` | FULL | NX | `0x4000` | OK |
| `libacf_libzimg_so.so` | 397,545 | `1c8e24f0b4f8db12` | `libacf_libzimg_so.so` | FULL | NX | `0x4000` | OK |
| `libacf_libzmq_so.so` | 727,529 | `b4733779a8165303` | `libacf_libzmq_so.so` | FULL | NX | `0x4000` | OK |
