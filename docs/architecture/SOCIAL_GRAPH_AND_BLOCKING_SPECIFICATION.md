# TECHNICAL SPECIFICATION: SOCIAL GRAPH & BLOCKING INTEGRITY ENGINE

**Module:** 34 — Social Network & Connections Service  
**Author:** Principal Software Architect  

---

## 1. Graph State Model

The social network domain maintains a directed multigraph $G = (V, E_F, E_B)$, where:
- $V = \{ (T, id) \mid T \in \{ \text{USER}, \text{COMPANY} \}, id \in \mathbb{N}^+ \}$ is the set of all profile nodes.
- $E_F \subseteq V \times V$ is the set of directed follow edges: $(u, v) \in E_F$ indicates profile $u$ follows profile $v$.
- $E_B \subseteq V \times V$ is the set of directed block edges: $(u, v) \in E_B$ indicates profile $u$ blocks profile $v$.

### 1.1 Invariants
1. **Irreflexivity of Follow:** $\forall u \in V, (u, u) \notin E_F$. A node cannot follow itself.
2. **Irreflexivity of Block:** $\forall u \in V, (u, u) \notin E_B$. A node cannot block itself.
3. **Mutual Exclusivity of Block and Follow:**
   $$\forall u, v \in V, \quad ((u, v) \in E_B \lor (v, u) \in E_B) \implies ((u, v) \notin E_F \land (v, u) \notin E_F)$$
   If either party has blocked the other, all follow relationships in both directions must be severed and no new follow edges can be created.

---

## 2. Block Lifecycle & Atomic Severing Sequence

When profile $u$ executes a block against profile $v$:
1. Check self-blocking invariant ($u \neq v$). If $u = v$, reject with `BAD_REQUEST`.
2. Persist $(u, v)$ in `blocks` table with unique constraint `uk_blocker_blocked`.
3. In the same database transaction:
   - Execute: `DELETE FROM follows WHERE follower_type = u.type AND follower_id = u.id AND target_type = v.type AND target_id = v.id`
   - Execute: `DELETE FROM follows WHERE follower_type = v.type AND follower_id = v.id AND target_type = u.type AND target_id = u.id`
4. Publish `SOCIAL_BLOCK_CREATED` outbox event to notify downstream services (Messaging Service terminates active direct chats; Notification Service suppresses alerts).

---

## 3. Bidirectional Block Evaluation Query

To determine whether an interaction between profile $A$ and profile $B$ is permitted:
```sql
SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END
FROM Block b
WHERE (b.blockerType = :typeA AND b.blockerId = :idA AND b.blockedType = :typeB AND b.blockedId = :idB)
   OR (b.blockerType = :typeB AND b.blockerId = :idB AND b.blockedType = :typeA AND b.blockedId = :idA)
```
This is exposed over internal S2S API `/internal/v1/social/is-blocked` and cached with low TTL to guarantee sub-millisecond evaluation for Messaging and Feed services.
