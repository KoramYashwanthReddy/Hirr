# HUSP Module 75: Unified Resource Library

## Cross-Type Search, Filtering, and Sorting Engine

### 1. Purpose & Capabilities

The Unified Resource Library aggregates all search-related assets across subsystems into a single queryable catalog:
1. **Saved Searches** (`SAVED_SEARCH`): Active and scheduled candidate/job searches with alert statuses.
2. **Search Templates** (`SEARCH_TEMPLATE`): Parametric search blueprints with categories and domain tags.
3. **Generated Reports** (`SEARCH_REPORT`): Downloadable CSV, XLSX, and PDF export artifacts.
4. **Collections** (`SEARCH_COLLECTION`): Organized folders created by the user.

---

### 2. Multi-Attribute Filtering & Sorting Options

#### Filters:
- **Text Search (`query`)**: Case-insensitive substring matching against Title, Description, Domain, and Category.
- **Resource Type (`type`)**: Restricts results to a single resource kind.
- **Favorites Only (`favoriteOnly`)**: Limits results to starred assets.
- **Pinned Only (`pinnedOnly`)**: Limits results to pinned assets.

#### Sort Orders (`sort`):
- `MODIFIED_DESC`: Ordered by most recent access or modification timestamp.
- `CREATED_DESC`: Chronological order of creation.
- `NAME_ASC`: Lexicographical order (A to Z).
- `NAME_DESC`: Reverse lexicographical order (Z to A).
- `MOST_FREQUENT`: Pinned assets first, followed by favorites, followed by highest access count.

---

### 3. Client Interaction Model

Each resource card in the library surfaces:
- **Type Badge**: Visually distinguishes whether the asset is a Saved Search, Template, Report, or Collection.
- **Quick Actions**:
  - `★ Star / Unstar`
  - `📌 Pin / Unpin`
  - `Open / Execute`

