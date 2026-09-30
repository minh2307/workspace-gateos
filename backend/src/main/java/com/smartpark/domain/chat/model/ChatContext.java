package com.smartpark.domain.chat.model;

import java.util.List;
import java.util.Map;

public record ChatContext(Map<String, Object> facts, List<String> sources) { }
