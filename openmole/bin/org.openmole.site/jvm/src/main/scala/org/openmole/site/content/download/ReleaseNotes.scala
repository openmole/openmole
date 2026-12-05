package org.openmole.site.content.download

/*
 * Copyright (C) 2023 Romain Reuillon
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

import org.openmole.site.content.header.*

object ReleaseNotesValue:
  lazy val closedIssues = Map(
    "12" -> "https://github.com/openmole/openmole/milestone/10",
    "10" -> "https://github.com/openmole/openmole/milestone/8",
    "9" -> "https://github.com/openmole/openmole/milestone/7?closed=1",
    "8" -> "https://github.com/openmole/openmole/milestone/4?closed=1",
    "7" -> "https://github.com/openmole/openmole/milestone/3?closed=1",
    "6.2" -> "",
    "6.1" -> "https://github.com/openmole/openmole/milestone/6?closed=1",
    "6.0" -> "https://github.com/openmole/openmole/milestone/2?closed=1"
  )

import ReleaseNotesValue.*

object ReleaseNotes extends PageContent(html"""

${h2{"V25 | F F"}}


${
  notes("""
    - Engine: Implement OMR format version 2
    - Plugin: Use UV instead of PIP to install package in the python task
    - Plugin: Resume download on connection error for container layers
    - Plugin: Improve robustness of container resources injection and volume binding
    - Plugin: Fix container repository parsing
    - PLugin: Fix downloading container images from altenative repositories
    - GUI: Full GUI rework
    - GUI: Display container cache size
    - GUI: Add refresh button for execution output
  """)
}

${h2{"V24 | Elevem Elevators"}}

${
  notes("""
    - Engine: Upgrade Scala Version
    - Engine: Reduce memory footprint of OMR export in append mode
    - Engine: Optimize computation of directory hash
    - Task: Use faster directory overlay instead of ext3 for container based tasks
    - Method: Fix deterministic HDOSE
    - Method: Use initial distance of 0.0 for HDOSE
    - DSL: Make it possible to specify when to condition the execution of method hooks
    - GUI: Remove CSV view of results
    - GUI: Add size info in the result table
    - GUI: Improve display delay of plot panel
  """)
}

${h2{"V23 | Deliberate Drift"}}

${
  notes("""
    - Engine: Speed up container building
    - Engine: docker container from Singularity to Apptainer
    - Engine: Capture a compile time type in ValType alongs with the manifest
    - Method: Reduce PSE an PPSE memory footprint
    - Method: Use acceptance rather than a rejcetion condition in evolution methods
    - Method: Fix possible NaN inputs in evolution algorithms
    - Method: Implement elitism batching
    - Compute: Implement memory requirement for MiniClust
    - GUI: Implement wizard for the nlogox file format
    - GUI: fix dimension switch in 2D plot
  """)
}


${h2{"V22 | Cranky Crocodile"}}

${
  notes("""
    - Use GAMA batch mode in GAMATask instead of legacy mode
    - Optimise OMR json reading
    - Fix Saltelli Sobol indices
    - Implement sampling reading from an OMR file
    - Allow to combine minus syntax and evaluate in evolution methods
    - Reduce launch time using ESBuild instead of Webpack
    - Reduce js size using ESBuild minification
    - Integrate Netlogo 7
    - Update container version (Python, Julia, Scilab)
    - Resources embedding in SIF container files to avoid archive extraction
    - Display of staging in GUI during the Preparing phase
    - Better isolate containers from the host system
    - Update Scala version to 3.8.1
    - Fix bugs
  """)
}

""")

