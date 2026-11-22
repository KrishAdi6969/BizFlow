package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.Alert;

/** Query projection pairing an {@link Alert} with whether the requesting user has read it. */
public record AlertWithReadState(Alert alert, boolean read) {
}
