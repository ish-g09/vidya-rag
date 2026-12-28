# Part C: 25 Private Universities Scored for an AI-Enabled Campus (Coding Pro)

## Goal
Rank 25 private and deemed-to-be universities in India as high-fit institutional buyers for **Coding Pro** (AI & Data Science Centres of Excellence, AI-enabled exams/interviews, and job-prep platforms) using only public data (NIRF 2024 Engineering Rankings, NAAC accreditation grades, and official university websites).

## Feature Engineering & Weights (Total = 100%)
Each feature is normalised to a `0–10` scale and weighted by its commercial relevance to a Vice Chancellor / Dean buying an AI-enabled campus:

| Feature | Weight | Why it matters for Coding Pro | Scoring Rule |
|---|---|---|---|
| **NIRF 2024 Engineering Rank** | **25%** | Signals academic credibility, active AICTE/NEP alignment, and willingness to invest in flagship tech labs. | `max(1, min(10, 10.5 - rank/20))`; `NA` (unranked) = `4.0`. Rank bands (e.g. 101–150) use midpoint `125`. |
| **Student Scale Tier** | **20%** | Seat-based / campus-wide AI exam & interview licensing scales directly with engineering cohort size. | `Large` = `10`, `Medium` = `7`, `Small` = `4`. |
| **NAAC Grade** | **15%** | Higher NAAC grades correlate with institutional governance, accreditation-driven budgets, and quality mandates. | `A++` = `10`, `A+` = `8.5`, `A` = `7`. |
| **Existing B.Tech AI & DS / AI & ML** | **15%** | Universities already running AI/DS degrees have immediate demand for CoE labs, applied projects, and AI assessments. | `Yes` = `10`, `No` = `3`. |
| **Industry & Placement Focus** | **15%** | Campuses competing on placement outcomes are the strongest buyers for AI interviews and job-prep tooling. | `High` = `10`, `Medium` = `7`, `Low` = `4`. |
| **Multi-Campus Footprint** | **10%** | Multi-campus private groups have centralised procurement and can roll out a CoE across multiple cities once validated. | `Yes` = `10`, `No` = `4`. |

## Why the Top 5 Are at the Top
1. **Vellore Institute of Technology (VIT) (#1, 99.88/100)**: Highest-ranked private engineering institution in NIRF 2024 (#11), NAAC `A++`, massive engineering intake across multiple campuses (Vellore, Chennai, AP, Bhopal), and strong placement-driven demand.
2. **SRM Institute of Science and Technology (SRMIST) (#2, 99.62/100)**: NIRF 2024 #13, NAAC `A++`, multi-campus scale (Kattankulathur, Ramapuram, NCR, etc.) and dedicated AI/DS programs.
3. **Amrita Vishwa Vidyapeetham (#3, 98.38/100)**: NIRF 2024 #23, NAAC `A++`, multi-campus engineering presence (Coimbatore, Amritapuri, Bengaluru, Chennai) with strong research & industry ties.
4. **Manipal Academy of Higher Education (MAHE) (#4, 95.0/100)**: NIRF 2024 #50, NAAC `A++`, large multi-campus engineering cohorts, and strong industry placement outcomes.
5. **KL University (KLEF) (#5, 92.38/100)**: NIRF 2024 #35, NAAC `A++`, multi-campus footprint (Vaddeswaram, Hyderabad), and large B.Tech AI/DS cohorts.

## Honest Caveats
- **Rank-band midpoints**: NIRF publishes exact ranks only for the top 100 Engineering institutions; institutions in the `101–150` or `151–200` bands are represented by their band midpoints (`125`, `175`).
- **NIRF participation bias**: Some strong private universities (e.g., Shiv Nadar University) rank in the *Overall/University* category rather than standalone Engineering, so they receive a conservative `NA` score (`4.0`) on the Engineering-rank feature.
- **Scale & Placement tiers**: Because exact B.Tech-only headcounts and audited median CTCs vary across disclosure formats, scale and placement are bucketed into transparent 3-level tiers (`Large/Medium/Small`, `High/Medium/Low`) rather than inventing unverified numbers.
