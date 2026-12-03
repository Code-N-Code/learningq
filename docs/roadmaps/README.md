# LearningQ roadmaps

Keep the original account-management plan and the new course/learning plan together.

| Document | Contents |
| --- | --- |
| [Original user management roadmap](learningq-user-management-mysql-android-roadmap.pdf) | Unchanged 28 October 2026 revision 1.1 PDF: backend 01-28 and Android authentication A1-A4. |
| [Course and learning roadmap PDF](learningq-course-learning-roadmap.pdf) | 4 December 2026 plan: C1-C11 plus Android learning M1-M4 and release gates R1-R6. |
| [Editable course and learning roadmap](learningq-course-learning-roadmap.md) | Same planned content as the new PDF, editable in Git. |

The tracks retain separate numbering. C8 covers enrolment, C9 progress tracking,
and C10 the interleaved learning queue. C1-C7 can precede login; C8-C11 require
user-management 14-15. Android course screens complement, rather than replace,
the original Android authentication milestones. Release gates cover content
lifecycle, account deletion, security/privacy, operations, usability and evidence.

## Status and historical decisions

The repository was checked on 4 December 2026. User-management implementation is
through milestone 13; latest observed commit is `1dd32a0`. New course, learning
and mobile milestones are plans. Record implementation, test results and deployed
revisions separately; code presence is not proof of verification or deployment.

The original PDF is an archive and was not edited. Some of its initial proposals
have since changed: the project uses MariaDB 11.8; the chosen password rule is
8-128 Unicode code points with an uppercase letter and a special character; the
API is hosted on Cloud Run at `https://api.icodencode.com`, with the website at
`https://icodencode.com` and Hostinger SMTP. Consult the current project README,
source and explicit user instructions rather than treating the archived plan as
current configuration or authorization.

The user owns testing, commits and deployments. Do not execute the original PDF's
commit instructions automatically, and do not implement every planned milestone
without a user request. This documentation task changes no application behavior.

## Original copy integrity

Copied from the user-provided Downloads PDF, preserving all bytes.

SHA-256: `72a85862b30473f947bb4aaa9c1fec9ae0ed0ea2fc3aa81a0ff09e7d0780a48a`

## Maintaining the new plan

Use the Markdown edition for edits and keep its PDF edition in sync. Mark working
assumptions as decisions until agreed. After each implemented milestone, record
scope, commit hash, checks, migration versions, deployed revision, limitations and
next step. Preserve the original PDF and original/new milestone IDs.
