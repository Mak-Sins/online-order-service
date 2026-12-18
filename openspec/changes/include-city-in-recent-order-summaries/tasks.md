# Tasks

## 1. Recent-order projection

- [x] 1.1 Add the optional city value to the recent-order projection and summary DTO; verify V2 delivery, legacy, and address-less order cases while preserving the existing ordering and 30-order limit in persistence integration tests.
- [ ] 1.2 Update recent-order controller tests to verify city serialization when present, omission when absent, and continued exclusion of the full payload and hash; run the focused Online Order Service tests.
