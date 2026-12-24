package com.talentmatch.job;

import java.util.List;

public interface JobSourceProvider {
    String code();
    boolean enabled();
    boolean fullSnapshot();
    List<RawJob> fetch();
}
