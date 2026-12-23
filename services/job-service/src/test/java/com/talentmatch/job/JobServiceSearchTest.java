package com.talentmatch.job;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.data.domain.Page.empty;

class JobServiceSearchTest {

    @Test
    void convertsMissingFiltersToTypedEmptyStringsForPostgresQuery() {
        JobRepository jobs = mock(JobRepository.class);
        when(jobs.search("", "", PageRequest.of(0, 20))).thenReturn(empty());
        JobService service = new JobService(jobs, List.of(), mock(PlatformTransactionManager.class));
        Pageable pageable = PageRequest.of(0, 20);

        service.search(null, null, pageable);

        verify(jobs).search("", "", pageable);
    }
}
