# Media library

The DDPlayTV media library associates series episodes with files from configured storage sources.

## Language

**Episode**

An installment of a series, identified by its season and episode numbers. An **Episode** can have multiple **File versions**.

**File version**

A specific media file identified in a storage source and associated with one or more **Episodes**. Its viewing progress and episode associations can outlast the file.

**Associated directory**

A directory in a storage source that contains or has contained an identified **File version** of the series.

**Episode scan**

A check of a series' **Associated directories** across its storage sources for new, present, or missing **File versions**.

**Playable file version**

A **File version** currently eligible to supply an **Episode** based on its source, binding, and last confirmed availability.

**Missing file version**

A previously identified **File version** confirmed absent by a complete check of its **Associated directory**.

**Missing episode**

A previously identified **Episode** whose known **File versions** are all **Missing file versions**.
