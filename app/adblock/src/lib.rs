// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Based on lib.rs of mlm-games/adblock-rs-kt-wrapper (MPL-2.0), cut down to what the Suki uses and renamed for its Kotlin class.

use adblock::lists::{FilterSet, ParseOptions};
use adblock::request::Request;
use adblock::Engine;
use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jboolean, jbyteArray, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use std::sync::Mutex;

fn engine_at(ptr: jlong) -> Option<&'static Mutex<Engine>> {
    if ptr == 0 {
        None
    } else {
        Some(unsafe { &*(ptr as *const Mutex<Engine>) })
    }
}

fn boxed(engine: Engine) -> jlong {
    Box::into_raw(Box::new(Mutex::new(engine))) as jlong
}

// An engine made from the text of the filter lists, joined by new lines.
#[no_mangle]
pub extern "system" fn Java_com_sumizuri_app_source_browser_adblock_AdBlockNative_create<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
    rules: JString<'l>,
) -> jlong {
    let rules: String = match env.get_string(&rules) {
        Ok(text) => text.into(),
        Err(_) => return 0,
    };
    let mut set = FilterSet::new(false);
    set.add_filter_list(rules.to_string(), ParseOptions::default());
    boxed(Engine::new_with_filter_set(set))
}

// An engine read back from what save gave, or 0 when the bytes are of another version.
#[no_mangle]
pub extern "system" fn Java_com_sumizuri_app_source_browser_adblock_AdBlockNative_load<'l>(
    env: JNIEnv<'l>,
    _class: JClass<'l>,
    data: JByteArray<'l>,
) -> jlong {
    let Ok(bytes) = env.convert_byte_array(&data) else { return 0 };
    let mut engine = Engine::default();
    if engine.deserialize(&bytes).is_err() {
        return 0;
    }
    boxed(engine)
}

#[no_mangle]
pub extern "system" fn Java_com_sumizuri_app_source_browser_adblock_AdBlockNative_save<'l>(
    env: JNIEnv<'l>,
    _class: JClass<'l>,
    ptr: jlong,
) -> jbyteArray {
    let bytes = engine_at(ptr).and_then(|e| e.lock().ok()).map(|e| e.serialize()).unwrap_or_default();
    env.byte_array_from_slice(&bytes).map(|a| a.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_sumizuri_app_source_browser_adblock_AdBlockNative_free(
    _env: JNIEnv,
    _class: JClass,
    ptr: jlong,
) {
    if ptr != 0 {
        unsafe { drop(Box::from_raw(ptr as *mut Mutex<Engine>)) }
    }
}

// Whether a request of a page is an ad or a tracker. The type is the one of uBlock: script, image, xhr, sub_frame, and so on.
#[no_mangle]
pub extern "system" fn Java_com_sumizuri_app_source_browser_adblock_AdBlockNative_blocks<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
    ptr: jlong,
    url: JString<'l>,
    page: JString<'l>,
    kind: JString<'l>,
) -> jboolean {
    let Some(engine) = engine_at(ptr).and_then(|e| e.lock().ok()) else { return JNI_FALSE };
    let (Ok(url), Ok(page), Ok(kind)) = (env.get_string(&url), env.get_string(&page), env.get_string(&kind)) else {
        return JNI_FALSE;
    };
    let (url, page, kind): (String, String, String) = (url.into(), page.into(), kind.into());
    match Request::new(&url, &page, &kind, "") {
        Ok(request) if engine.check_network_request(&request).should_block() => JNI_TRUE,
        _ => JNI_FALSE,
    }
}

// The CSS that hides the ads of a page, or an empty text.
#[no_mangle]
pub extern "system" fn Java_com_sumizuri_app_source_browser_adblock_AdBlockNative_hideCss<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
    ptr: jlong,
    url: JString<'l>,
) -> jstring {
    let css = (|| {
        let engine = engine_at(ptr)?.lock().ok()?;
        let url: String = env.get_string(&url).ok()?.into();
        let selectors: Vec<String> = engine.url_cosmetic_resources(&url).hide_selectors.into_iter().collect();
        Some(css_of(&selectors))
    })()
    .unwrap_or_default();
    env.new_string(css).map(|s| s.into_raw()).unwrap_or(std::ptr::null_mut())
}

fn css_of(selectors: &[String]) -> String {
    if selectors.is_empty() {
        String::new()
    } else {
        format!("{}{{display:none!important}}", selectors.join(","))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn engine(rules: &str) -> Engine {
        let mut set = FilterSet::new(false);
        set.add_filter_list(rules.to_string(), ParseOptions::default());
        Engine::new_with_filter_set(set)
    }

    #[test]
    fn blocks_ads_and_lets_the_rest_through() {
        let e = engine("||doubleclick.net^\nexample.com##.ad-banner");
        let ad = Request::new("https://ad.doubleclick.net/x.js", "https://es.mangacrab.org/", "script", "").unwrap();
        let page = Request::new("https://es.mangacrab.org/cover.jpg", "https://es.mangacrab.org/", "image", "").unwrap();
        assert!(e.check_network_request(&ad).should_block());
        assert!(!e.check_network_request(&page).should_block());
        let hide: Vec<String> = e.url_cosmetic_resources("https://example.com/").hide_selectors.into_iter().collect();
        assert_eq!(css_of(&hide), ".ad-banner{display:none!important}");
    }

    #[test]
    fn a_saved_engine_comes_back() {
        let bytes = engine("||ads.example.com^").serialize();
        let mut back = Engine::default();
        back.deserialize(&bytes).unwrap();
        let ad = Request::new("https://ads.example.com/b.gif", "https://example.com/", "image", "").unwrap();
        assert!(back.check_network_request(&ad).should_block());
    }
}
