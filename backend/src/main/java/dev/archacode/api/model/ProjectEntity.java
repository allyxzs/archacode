package dev.archacode.api.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/** Projeto analisado. */
@Node("Project")
public class ProjectEntity {
  @Id private String id;
  private String name;
  private String rootPath;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public String getRootPath() { return rootPath; }
  public void setRootPath(String rootPath) { this.rootPath = rootPath; }
}
