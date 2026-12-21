use scraper::{Html, Selector};
use std::{collections::{HashSet, VecDeque}, fs, thread, time::Duration};
use url::Url;

const PER_SITE: usize = 100;

fn fetch(url: &str) -> Option<String> {
    ureq::get(url).set("User-Agent", "HaraSearch/0.1 (personal hobby crawler)")
        .timeout(Duration::from_secs(15)).call().ok()?.into_string().ok()
}

fn disallowed(start: &Url) -> Vec<String> {
    let robots = start.join("/robots.txt").ok().and_then(|u| fetch(u.as_str())).unwrap_or_default();
    let (mut ours, mut out) = (false, Vec::new());
    for line in robots.lines() {
        let Some((k, v)) = line.split_once(':') else { continue };
        match (k.trim().to_lowercase().as_str(), v.trim()) {
            ("user-agent", a) => ours = a == "*",
            ("disallow", p) if ours && !p.is_empty() => out.push(p.to_string()),
            _ => {}
        }
    }
    out
}

fn main() {
    let (title, body, link) = (Selector::parse("title").unwrap(), Selector::parse("p, h1, h2, h3, li").unwrap(), Selector::parse("a[href]").unwrap());
    let mut index = String::new();
    let mut seen = HashSet::new();
    for start in fs::read_to_string("sites.txt").expect("sites.txt").lines().filter_map(|l| Url::parse(l.trim()).ok()) {
        let skip = disallowed(&start);
        let prefix = if start.path().starts_with("/wiki/") { "/wiki/" } else { start.path() };
        let mut queue = VecDeque::from([start.clone()]);
        let mut count = 0;
        while let Some(url) = queue.pop_front() {
            if count >= PER_SITE { break; }
            if !seen.insert(url.to_string()) || skip.iter().any(|p| url.path().starts_with(p)) { continue; }
            thread::sleep(Duration::from_millis(500));
            let Some(page) = fetch(url.as_str()) else { continue };
            let doc = Html::parse_document(&page);
            let clean = |s: String| s.split_whitespace().collect::<Vec<_>>().join(" ");
            let name = clean(doc.select(&title).flat_map(|e| e.text()).collect());
            let text: String = clean(doc.select(&body).flat_map(|e| e.text()).collect::<Vec<_>>().join(" ")).chars().take(3000).collect();
            index.push_str(&format!("{url}\t{name}\t{text}\n"));
            count += 1;
            for href in doc.select(&link).filter_map(|a| a.value().attr("href")) {
                let Ok(mut next) = url.join(href) else { continue };
                next.set_fragment(None);
                if next.host_str() == start.host_str() && next.path().starts_with(prefix) && !next.path().contains(':') && next.query().is_none() {
                    queue.push_back(next);
                }
            }
        }
        println!("{start}: {count} pages");
    }
    assert!(!index.is_empty(), "nothing crawled");
    fs::write("../app/src/main/assets/index.tsv", index).expect("write index");
}
