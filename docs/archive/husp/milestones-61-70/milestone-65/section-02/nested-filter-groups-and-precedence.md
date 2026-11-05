# Module 65 — Nested Filter Groups and Precedence

## 1. Group Hierarchy & Precedence
Complex recruitment queries frequently require nested grouping to express logic such as:
> Candidates who know Java AND Spring Boot, AND who are located in either Hyderabad OR Bengaluru, but EXCLUDING anyone who worked at Acme Corp.

Module 65 represents this using a recursive group tree:
```
Root Group (AND)
├── Sub-Group 1 (AND)
│   ├── Rule: skills CONTAINS_ALL [Java, Spring Boot]
│   └── Rule: experience >= 3
└── Sub-Group 2 (OR)
    ├── Rule: location = "Hyderabad"
    └── Rule: location = "Bengaluru"
```

Compiled Boolean Expression:
```
(((skills:"Java" AND skills:"Spring Boot") AND experience:>=3) AND (location:"Hyderabad" OR location:"Bengaluru"))
```

## 2. Guardrails & Limits
To prevent denial-of-service via deeply nested or excessively complex ASTs, the engine enforces strict compile-time limits:
1. **Maximum Nesting Depth**: $\le 5$ levels deep.
2. **Maximum Total Rules**: $\le 32$ total atomic condition rules across all groups.

Any payload violating these limits fails validation deterministically with an explicit error before any query execution or database communication.

