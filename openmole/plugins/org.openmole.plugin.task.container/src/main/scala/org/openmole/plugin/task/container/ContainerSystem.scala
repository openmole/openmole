package org.openmole.plugin.task.container

/*
 * Copyright (C) 2025 Romain Reuillon
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

import org.openmole.core.dsl.*
import org.openmole.core.dsl.extension.*

object ContainerSystem:
  given Conversion[testing, ContainerSystem] = _ => cachedInstall
  
  enum SingularityVariant:
    case Singularity, Apptainer

  def cachedInstall = SingularityDirectoryOverlay(embedResources = false)
  
  def defaultBuildSystem = BuildSystem.Flat
  
  enum BuildSystem:
    case Flat, Buildah

sealed trait ContainerSystem
case class SingularityDirectoryOverlay(verbose: Boolean = false, embedResources: Boolean = true, debug: Boolean = false, userNamespace: OptionalArgument[Boolean] = None, buildSystem: ContainerSystem.BuildSystem = ContainerSystem.defaultBuildSystem) extends ContainerSystem
case class SingularityOverlay(reuse: Boolean = true, size: Information = 2.gigabyte, verbose: Boolean = false, copy: Boolean = false, embedResources: Boolean = true, debug: Boolean = false, userNamespace: OptionalArgument[Boolean] = None, buildSystem: ContainerSystem.BuildSystem = ContainerSystem.defaultBuildSystem) extends ContainerSystem
case class SingularityMemory(verbose: Boolean = false, embedResources: Boolean = true, debug: Boolean = false, userNamespace: OptionalArgument[Boolean] = None, buildSystem: ContainerSystem.BuildSystem = ContainerSystem.defaultBuildSystem) extends ContainerSystem
case class SingularityFlatImage(duplicateImage: Boolean = true, reuseContainer: Boolean = true, verbose: Boolean = false, isolatedDirectories:  Seq[String] = Seq(), userNamespace: OptionalArgument[Boolean] = None) extends ContainerSystem

export ContainerSystem.SingularityVariant.*