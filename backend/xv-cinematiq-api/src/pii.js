// PII airgap: strips identity data out of anything headed to Claude, Supermemory or logs.
// Names can't be found reliably by pattern, so the vault never shares data with these paths;
// this catches what users type themselves (SSNs, cards, emails, phones, birth dates, addresses).

const SSN = /\b(?!000|666|9\d\d)\d{3}[-\s]?(?!00)\d{2}[-\s]?(?!0000)\d{4}\b/g;
const EMAIL = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g;
const PHONE = /(?<!\w)(?:\+?1[\s.-]?)?\(?\d{3}\)?[\s.-]\d{3}[\s.-]\d{4}(?!\w)/g;
const CARD = /\b(?:\d[ -]?){13,19}\b/g;
const DOB = /\b(born|birth(?:day|date)?|dob|d\.o\.b\.?)\b([^\n\d]{0,20})(\d{1,4}[/.-]\d{1,2}[/.-]\d{1,4})/gi;
const STREET = /\b\d{1,6}\s+(?:[NSEW]\.?\s+)?(?:[A-Z0-9][a-zA-Z0-9]*\s+){1,4}(?:Street|St|Avenue|Ave|Road|Rd|Boulevard|Blvd|Drive|Dr|Lane|Ln|Court|Ct|Way|Place|Pl|Terrace|Ter|Parkway|Pkwy|Circle|Cir|Highway|Hwy)\b\.?(?:\s*(?:Apt|Unit|Suite|Ste|#)\s*\w+)?/g;

function luhn(digits) {
  let sum = 0;
  let alt = false;
  for (let i = digits.length - 1; i >= 0; i--) {
    let n = digits.charCodeAt(i) - 48;
    if (alt) { n *= 2; if (n > 9) n -= 9; }
    sum += n;
    alt = !alt;
  }
  return sum % 10 === 0;
}

/** Returns the text with identity data swapped for tags like [SSN] or [EMAIL]. */
export function redactPii(text) {
  let s = String(text ?? "");
  s = s.replace(CARD, (m) => {
    const d = m.replace(/\D/g, "");
    return d.length >= 13 && d.length <= 19 && luhn(d) ? "[CARD]" : m;
  });
  s = s.replace(EMAIL, "[EMAIL]");
  s = s.replace(SSN, "[SSN]");
  s = s.replace(PHONE, "[PHONE]");
  s = s.replace(DOB, (_m, word, gap) => `${word}${gap}[DOB]`);
  s = s.replace(STREET, "[ADDRESS]");
  return s;
}

/** True when the text still holds something that looks like a SSN, card or email. */
export function hasPii(text) {
  return redactPii(text) !== String(text ?? "");
}
