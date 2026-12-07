package ua.conference.loader;

import java.util.List;

public record LoadResult(int readCount, int addedCount, List<RejectedRecord> rejected) {
    public LoadResult {
        rejected = List.copyOf(rejected);
    }

    public int rejectedRecordCount() {
        return rejected.stream()
                .map(RejectedRecord::recordNumber)
                .distinct()
                .toList()
                .size();
    }
}
