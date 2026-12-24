# Resume processing

Resume-service owns uploaded files and parsed-resume metadata. Recommendation-service obtains parsed candidate data through an authenticated internal API rather than querying resume storage directly.

Uploads accept only `.pdf` and `.docx`. The service rejects files over 5 MB, a MIME type outside PDF and DOCX, and content whose leading bytes do not match that type. PDF extraction uses PDFBox and stops above 20 pages. Encrypted PDFs are rejected. DOCX extraction uses Apache POI, with a zip inflation guard and a paragraph cap. Tika is used to detect type, not to parse the document body.

Stored names are `<uuid>.pdf` or `<uuid>.docx` inside the configured directory. The original filename is kept only as display metadata, after taking the last path segment. Deletes refuse paths that normalize outside that directory.

## What the parser will return

`ResumeParser` reads the extracted text. It can fill:

- name, when an early line looks like two to four words and contains no digits
- the first email and the first phone number
- the summary section
- experience lines that contain a title keyword or `Title at Company`, plus a year range on a nearby line
- years of experience as the sum of those year spans, or an explicit `N years` phrase when no ranges exist
- education lines, certifications, and project names
- skills that appear in `SkillDictionary`

If a field is not in the text, it stays null or empty. The parser does not infer a name from the email local part, and it does not add a skill that is not in the dictionary. Unknown job-board skills can still be stored later as category `OTHER` when a provider or the candidate submits that exact string.

## Status and retry

A resume moves through `PENDING`, `PROCESSING`, `COMPLETED`, or `FAILED`. A replacement marks the previous file `REPLACED` and deletes its bytes. Parsing counts attempts. The third failure cannot be retried. `POST /api/resumes/{id}/retry` is only valid for `FAILED`.

Production configuration parses asynchronously. The test profile parses on the request thread so the HTTP response already contains the terminal status. The file row is committed before parsing starts, including in the async case.

## What a new upload overwrites

Parsed experience, education, certifications, projects, and resume-sourced skills are replaced. Skills the candidate added through the API use source `MANUAL` and are kept. Preferences are not touched. The profile version increments, which changes the recommendation cache key.

Resume text is not written to logs. Failures store a clipped message such as "No text could be extracted" or "Encrypted PDFs are not accepted".
