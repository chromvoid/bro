//! Models are shared and immutable. A session belongs to one Java worker thread.
//! No native pointers cross JNI, including on interruption or a failed model load.
use jni::objects::{JByteArray, JObject};
use jni::sys::{jboolean, jstring};
use jni::JNIEnv;
use std::cell::RefCell;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::OnceLock;
use std::time::Instant;
use tinyasr::{Event, Files, Models, Options, Session, Word};

const DICTATION_LANGUAGE: &str = "ru";
static MODELS: OnceLock<Models> = OnceLock::new();

struct Stream {
    session: Session<'static>,
    committed: String,
    partial: String,
}

thread_local! {
    static STREAM: RefCell<Option<Stream>> = const { RefCell::new(None) };
}

fn append(text: &mut String, words: Vec<Word>) {
    for word in words {
        if !word.join && !text.is_empty() {
            text.push(' ');
        }
        text.push_str(&word.text);
    }
}

impl Stream {
    fn update(&mut self, events: Vec<Event>, done: bool) -> Option<String> {
        let mut changed = done;
        for event in events {
            match event {
                Event::Commit(words) => {
                    append(&mut self.committed, words);
                    self.partial.clear();
                }
                Event::Replace(words) => {
                    self.committed.clear();
                    append(&mut self.committed, words);
                    self.partial.clear();
                }
                Event::Partial { mut open, tail } => {
                    open.extend(tail);
                    self.partial.clone_from(&self.committed);
                    append(&mut self.partial, open);
                }
                Event::Language(_) | Event::Eou { .. } => continue,
            }
            changed = true;
        }
        changed.then(|| {
            if done || self.partial.is_empty() {
                self.committed.clone()
            } else {
                self.partial.clone()
            }
        })
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_assistant_mobile_android_TinyAsr_load(
    env: JNIEnv, _: JObject, asr: JByteArray, vad: JByteArray,
) -> jboolean {
    catch_unwind(AssertUnwindSafe(|| {
        let Ok(asr) = env.convert_byte_array(asr) else { return false };
        let Ok(vad) = env.convert_byte_array(vad) else { return false };
        let Ok(model) = Models::load(Files { asr: &asr, vad: &vad }) else { return false };
        // TinyASR falls back to every language if none of the requested codes exist.
        if !model.langs().contains(&DICTATION_LANGUAGE) { return false; }
        MODELS.set(model).is_ok()
    })).unwrap_or(false) as jboolean
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_assistant_mobile_android_TinyAsr_begin(
    _env: JNIEnv, _: JObject,
) -> jboolean {
    catch_unwind(|| {
        let Some(model) = MODELS.get() else { return false };
        let start = Instant::now();
        let options = Options {
            clock: Some(Box::new(move || start.elapsed().as_secs_f64())),
            ..Options::default()
        };
        STREAM.with_borrow_mut(|slot| {
            if slot.is_some() { return false; }
            let mut session = Session::new(model, &[DICTATION_LANGUAGE], options);
            // Give speech starting at sample zero left context without delaying capture.
            // 320 ms at 16 kHz aligns both the 40 ms ASR and 32 ms internal VAD frames.
            let _ = session.push(&[0.0; 5_120]);
            *slot = Some(Stream {
                session,
                committed: String::new(),
                partial: String::new(),
            });
            true
        })
    }).unwrap_or(false) as jboolean
}

// A null frame flushes the stream. A null result means the hypothesis did not change.
#[unsafe(no_mangle)]
pub extern "system" fn Java_assistant_mobile_android_TinyAsr_decode(
    mut env: JNIEnv, _: JObject, frame: JByteArray,
) -> jstring {
    let result = catch_unwind(AssertUnwindSafe(|| STREAM.with_borrow_mut(|slot| {
        let s = slot.as_mut().ok_or(())?;
        let done = frame.is_null();
        let events = if done {
            s.session.finish()
        } else {
            let bytes = env.convert_byte_array(frame).map_err(|_| ())?;
            if bytes.len() % 2 != 0 { return Err(()); }
            let samples: Vec<f32> = bytes.chunks_exact(2)
                .map(|pair| f32::from(i16::from_le_bytes([pair[0], pair[1]])) / 32768.0)
                .collect();
            s.session.push(&samples)
        };
        if s.session.lang() != DICTATION_LANGUAGE { return Err(()); }
        s.update(events, done).map(|t| env.new_string(t).map(|v| v.into_raw()).map_err(|_| ())).transpose()
    })));
    match result {
        Ok(Ok(text)) => text.unwrap_or(std::ptr::null_mut()),
        _ => {
            let _ = env.throw_new("java/lang/IllegalStateException", "TinyASR decode failed");
            std::ptr::null_mut()
        }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_assistant_mobile_android_TinyAsr_end(_env: JNIEnv, _: JObject) {
    let _ = catch_unwind(|| STREAM.set(None));
}
