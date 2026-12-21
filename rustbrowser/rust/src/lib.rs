use jni::{objects::{JClass, JString}, sys::jstring, JNIEnv};
use std::{fs, io::Write};
use url::Url;

fn resolve(input: &str) -> String {
    let s = input.trim();
    if s.starts_with("http://") || s.starts_with("https://") {
        return s.to_string();
    }
    if s.contains('.') && !s.contains(' ') {
        return format!("https://{s}");
    }
    Url::parse_with_params("https://search.local/", &[("q", s)])
        .map(String::from)
        .unwrap_or_default()
}

fn add(path: &str, url: &str) -> std::io::Result<()> {
    let old = fs::read_to_string(path).unwrap_or_default();
    if old.lines().any(|l| l == url) {
        return Ok(());
    }
    let mut f = fs::OpenOptions::new().create(true).append(true).open(path)?;
    writeln!(f, "{url}")
}

fn get(env: &mut JNIEnv, s: &JString) -> String {
    env.get_string(s).map(Into::into).unwrap_or_default()
}

fn out(env: &mut JNIEnv, s: &str) -> jstring {
    env.new_string(s).map(|j| j.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_hara_browser_Core_resolve(mut env: JNIEnv, _: JClass, input: JString) -> jstring {
    let input = get(&mut env, &input);
    out(&mut env, &resolve(&input))
}

#[no_mangle]
pub extern "system" fn Java_com_hara_browser_Core_addBookmark(mut env: JNIEnv, _: JClass, path: JString, url: JString) {
    let (path, url) = (get(&mut env, &path), get(&mut env, &url));
    let _ = add(&path, &url);
}

#[no_mangle]
pub extern "system" fn Java_com_hara_browser_Core_bookmarks(mut env: JNIEnv, _: JClass, path: JString) -> jstring {
    let path = get(&mut env, &path);
    out(&mut env, &fs::read_to_string(path).unwrap_or_default())
}

const ADS: &[&str] = &["doubleclick.net", "googlesyndication.com", "googleadservices.com", "google-analytics.com",
    "adnxs.com", "taboola.com", "outbrain.com", "criteo.com", "scorecardresearch.com", "amazon-adsystem.com"];

fn blocked(url: &str) -> bool {
    let Ok(u) = Url::parse(url) else { return false };
    let Some(host) = u.host_str() else { return false };
    ADS.iter().any(|d| host == *d || host.ends_with(&format!(".{d}")))
}

#[no_mangle]
pub extern "system" fn Java_com_hara_browser_Core_blocked(mut env: JNIEnv, _: JClass, url: JString) -> jni::sys::jboolean {
    let url = get(&mut env, &url);
    blocked(&url).into()
}

fn esc(s: &str) -> String {
    s.replace('&', "&amp;").replace('<', "&lt;").replace('>', "&gt;").replace('"', "&quot;")
}

fn search(index: &str, page: &str) -> String {
    let q = Url::parse(page).ok()
        .and_then(|u| u.query_pairs().find(|(k, _)| k == "q").map(|(_, v)| v.into_owned()))
        .unwrap_or_default();
    let terms: Vec<String> = q.to_lowercase().split_whitespace().map(String::from).collect();
    let mut hits: Vec<(usize, &str, &str, &str)> = index.lines().filter_map(|line| {
        let mut p = line.splitn(3, '\t');
        let (url, title, text) = (p.next()?, p.next()?, p.next()?);
        let (t, b) = (title.to_lowercase(), text.to_lowercase());
        let mut score = 0;
        for w in &terms {
            let n = t.matches(w.as_str()).count() * 20 + b.matches(w.as_str()).count();
            if n == 0 { return None; }
            score += n;
        }
        (score > 0).then_some((score, url, title, text))
    }).collect();
    hits.sort_by(|a, b| b.0.cmp(&a.0));
    let mut html = format!("<meta charset=utf-8><meta name=viewport content='width=device-width'><style>body{{background:#111;color:#bbb;font-family:sans-serif;padding:12px}}a{{color:#ff7a33;font-size:18px}}</style><h3>{} results for {}</h3>", hits.len(), esc(&q));
    for (_, url, title, text) in hits.into_iter().take(20) {
        let snippet: String = text.chars().take(160).collect();
        html += &format!("<p><a href=\"{}\">{}</a><br>{}</p>", esc(url), esc(title), esc(&snippet));
    }
    html
}

#[no_mangle]
pub extern "system" fn Java_com_hara_browser_Core_search(mut env: JNIEnv, _: JClass, path: JString, page: JString) -> jstring {
    let (path, page) = (get(&mut env, &path), get(&mut env, &page));
    out(&mut env, &search(&fs::read_to_string(path).unwrap_or_default(), &page))
}

#[cfg(test)]
mod tests {
    use super::{blocked, resolve};
    #[test]
    fn blocks() {
        assert!(blocked("https://ad.doubleclick.net/x"));
        assert!(!blocked("https://notdoubleclick.net/"));
    }
    #[test]
    fn resolves() {
        assert_eq!(resolve("rust-lang.org"), "https://rust-lang.org");
        assert_eq!(resolve("http://a.com"), "http://a.com");
        assert_eq!(resolve("rust jni"), "https://search.local/?q=rust+jni");
    }
}
