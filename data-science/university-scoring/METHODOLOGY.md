# Part C: 25 Private Universities Scored for an AI-Enabled Campus (Coding Pro)

## Goal
Rank 25 private and deemed-to-be universities in India as potential partners for **Coding Pro** (AI and Data Science Centres of Excellence, AI-enabled exams and interviews, and job preparation), using only public data from NIRF 2024 Engineering Rankings, NAAC accreditation records, and official university websites.

## Features and Weights (Total = 100%)
Each feature is scored on a `0 to 10` scale and weighted by how strongly it predicts fit and buying capacity for an AI-enabled campus:

| Feature | Weight | Why it matters for Coding Pro | Scoring rule |
|---|---|---|---|
| **NIRF 2024 Engineering Rank** | **25%** | Shows academic standing, AICTE/NEP alignment, and willingness to invest in flagship tech labs. | `max(1, min(10, 10.5 - rank/20))`; `NA` (unranked) = `4.0`. Rank bands (like 101 to 150) use the midpoint `125`. |
| **Student Scale Tier** | **20%** | Campus-wide AI exam and interview licences scale directly with engineering cohort size. | `Large` = `10`, `Medium` = `7`, `Small` = `4`. |
| **NAAC Grade** | **15%** | Higher NAAC grades reflect stronger governance and accreditation-linked lab budgets. | `A++` = `10`, `A+` = `8.5`, `A` = `7`. |
| **Existing B.Tech AI & DS / AI & ML** | **15%** | Universities already offering AI/DS degrees have immediate demand for CoE labs and applied assessments. | `Yes` = `10`, `No` = `3`. |
| **Industry and Placement Focus** | **15%** | Campuses competing on placement outcomes are the strongest buyers for AI interviews and job-prep tools. | `High` = `10`, `Medium` = `7`, `Low` = `4`. |
| **Multi-Campus Footprint** | **10%** | Multi-campus groups can pilot in one campus and roll out across sister campuses. | `Yes` = `10`, `No` = `4`. |

## Why the Top 5 Are at the Top
1. **Vellore Institute of Technology (VIT) (#1, 99.88/100):** Highest-ranked private engineering university in NIRF 2024 (#11), NAAC `A++`, large engineering intake across multiple campuses (Vellore, Chennai, AP, Bhopal), and strong placement demand.
2. **SRM Institute of Science and Technology (SRMIST) (#2, 99.62/100):** NIRF 2024 #13, NAAC `A++`, multi-campus scale (Kattankulathur, Ramapuram, NCR), and dedicated AI/DS programs.
3. **Amrita Vishwa Vidyapeetham (#3, 98.38/100):** NIRF 2024 #23, NAAC `A++`, multi-campus engineering presence (Coimbatore, Amritapuri, Bengaluru, Chennai) with strong industry and research ties.
4. **Manipal Academy of Higher Education (MAHE) (#4, 95.0/100):** NIRF 2024 #50, NAAC `A++`, large multi-campus engineering cohorts, and strong placement outcomes.
5. **KL University (KLEF) (#5, 92.38/100):** NIRF 2024 #35, NAAC `A++`, multi-campus footprint (Vaddeswaram, Hyderabad), and large B.Tech AI/DS cohorts.

## Honest Caveats
- **Rank-band midpoints:** NIRF publishes exact ranks only for the top 100 Engineering colleges. Institutions in the `101 to 150` or `151 to 200` bands are scored using their band midpoints (`125` and `175`).
- **NIRF category differences:** Some strong private universities (such as Shiv Nadar University) appear in the *Overall/University* rankings rather than standalone *Engineering*, so they receive a conservative `NA` score (`4.0`) on the Engineering-rank feature.
- **Tiered scale and placement:** Because B.Tech-only headcounts and audited median CTCs are not reported uniformly across all 25 universities, scale and placement are grouped into transparent 3-level tiers (`Large/Medium/Small`, `High/Medium/Low`) instead of guessing unverified numbers.
