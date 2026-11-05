# Module 66: Deterministic Matching Algorithm

## 1. Algorithmic Specification

The `SkillMatchingEngine` implements a deterministic matching algorithm. Given a list of job requirements $R = \{r_1, r_2, \dots, r_m\}$ and candidate skills $S = \{s_1, s_2, \dots, s_n\}$, the algorithm processes each requirement $r \in R$ against candidate skills $S$.

```
[Start Requirement Evaluation]
             |
             v
   Does candidate have skill matching 'r' exactly?
        /              \
     YES                NO
      |                  |
      v                  v
  Status: MATCHED     Does candidate have normalized match?
  Method: EXACT           /              \
                       YES                NO
                        |                  |
                        v                  v
                    Status: MATCHED     Does candidate have canonical match?
                    Method: NORMALIZED      /              \
                                         YES                NO
                                          |                  |
                                          v                  v
                                      Status: MATCHED     Does candidate have synonym match?
                                      Method: CANONICAL       /              \
                                                           YES                NO
                                                            |                  |
                                                            v                  v
                                                        Status: MATCHED     Does candidate have related skill?
                                                        Method: SYNONYM         /              \
                                                                             YES                NO
                                                                              |                  |
                                                                              v                  v
                                                                          Status: PARTIAL     Status: MISSING
                                                                          Method: RELATED     Method: NONE
```

---

## 2. Match Method Hierarchy and Confidence

| Match Method | Description | Confidence Weight | Match Status |
| :--- | :--- | :---: | :---: |
| **`EXACT`** | Raw string equals case-insensitively (`Java` == `java`) | 1.00 | `MATCHED` |
| **`NORMALIZED`** | Stripped punctuation and whitespace equals (`Node.js` == `nodejs`) | 1.00 | `MATCHED` |
| **`CANONICAL`** | Both resolve to the same canonical taxonomy identifier (`Core Java` $\rightarrow$ `Java`) | 1.00 | `MATCHED` |
| **`CONFIGURED_SYNONYM`**| Configured alias directly matches canonical root (`golang` $\rightarrow$ `Go`) | 0.95 | `MATCHED` |
| **`RELATED_SKILL`** | Explicitly declared taxonomy peer (`React` $\rightarrow$ `Next.js`) | 0.50 | `PARTIAL` |
| **`NONE`** | No match or blocked by negative boundary rule | 0.00 | `MISSING` |

---

## 3. Computational Complexity

- **Time Complexity**: $\mathcal{O}(M \times N)$ where $M$ is the number of job requirements (typically $5-15$) and $N$ is candidate skills (typically $10-30$). With in-memory hash sets for canonical and synonym lookups, lookup time is $\mathcal{O}(1)$. Average execution time per candidate is **$< 0.2$ milliseconds**.
- **Space Complexity**: $\mathcal{O}(M + N)$ temporary allocations for evaluation items.
- **Determinism Guarantee**: Same inputs strictly produce identical scores, explanations, and metrics on every run.
