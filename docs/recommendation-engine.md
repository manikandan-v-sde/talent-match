# Recommendation engine

`RecommendationEngine` in `talentmatch-core` is a deterministic weighted sum used by recommendation-service. It does not train a model and it does not call an external ranker.

## Inputs

The candidate view carries normalized skill keys, years of experience, current and historical titles, preferred titles, preferred skills, locations, work modes, employment types, salary bounds, excluded companies, and counts of earlier relevant or not-relevant feedback by canonical title.

The job view carries the title, company key, location, remote status, employment type, year range, salary, required skills, preferred skills, an expired flag, and the posted time.

## Components

Each component is a number from 0 to 1, multiplied by its weight, then by 100.

- **Required skills.** Hits divided by the number of required skills. If the job lists none, the score is 0.5 and the explanation says the component is neutral.
- **Preferred skills.** Average of two optional ratios: the candidate's coverage of the job's preferred skills, and the job's coverage of the candidate's preferred skills. If neither side listed preferred skills, the score is 0.5.
- **Title.** Best `TitleDictionary` similarity between the job title and the preferred titles. If no preferred titles exist, resume titles are used and the explanation says so. The same synonym family scores 1. A seniority difference inside the family scores 0.72. Otherwise the score is token Jaccard, or 0.8 when one normalized title contains the other.
- **Experience.** Inside the job's year range scores 1. Below the minimum, the score falls by 0.2 per missing year, floored at 0. Above the maximum, it falls more slowly and stays at least 0.4. Unknown years, or a job with no range and no level, score 0.5.
- **Location.** A remote job scores 1 when the candidate wants remote or has not set a mode. Otherwise the score mixes work mode with city, region, and country containment.
- **Employment and salary.** Matching employment scores 1 and a mismatch scores 0. Unknown employment scores 0.7. Overlapping salary ranges score 1. A missing salary on either side does not change the score.

Excluded companies and expired jobs are removed before scoring. Dismissed jobs are removed by the service.

## Feedback

After the weighted sum, each earlier "relevant" mark on the same canonical title adds 4 points, capped at 8. Each "not relevant" mark subtracts 8, capped at 16. The explanation states the adjustment. Dismissals remove the job instead of nudging the score.

## Output

The breakdown stores the raw component scores, the points each weight contributed, the feedback adjustment, the total, matched skills, missing required skills, the job's preferred skills, and notes. The total is clamped to 0–100 and rounded to one decimal.

## Tie-break

Higher total, then higher required-skill coverage, then later `postedAt`, then job id.

## Complexity

For `J` jobs, `S` skills on a job, and `T` titles compared, the scan is `O(J * (S + T))` time because skill checks are hash lookups. The result list is `O(J)` before the limit is applied. Space for the candidate skill set is `O(S)`. The service then keeps at most `talentmatch.recommendation.result-limit` rows, which defaults to 50.

In the service deployment, recommendation-service fetches candidate/profile data from auth-service and resume-service and up to 100 active jobs from job-service over authenticated internal REST calls before invoking this engine. The synchronous fetch is a current scale boundary; pagination and filtering should be measured and designed before increasing the catalog substantially.

## Incomplete profiles

An empty skill list does not invent skills. Required coverage is 0 when the job lists required skills, and the explanation says the profile has no skills. Missing titles, years, locations, or salary are neutral rather than zero, and each case is named in the notes.

## Weights

The original sketch gave "technical skills" 35 percent and "required skill coverage" 15 percent. Those two overlap. The shipped weights split technical overlap into required coverage (25 percent) and preferred coverage (15 percent) and keep title, experience, and location separate. Employment and salary share the last 10 percent. `ScoringWeights` and `TalentMatchProperties.Weights` reject a set that does not sum to 1.
