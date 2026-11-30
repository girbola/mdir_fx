
package com.girbola.controllers.importimages;

import com.girbola.fileinfo.FileInfo;
import javafx.concurrent.Task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.girbola.Main.simpleDates;

/**
 *	Returns a map 2020-08-29
 */
public class CreateDateList extends Task<Map<String, List<FileInfo>>> {

	private final List<FileInfo> list;

	public CreateDateList(List<FileInfo> aList) {
		this.list = aList;
	}

	@Override
	protected Map<String, List<FileInfo>> call() {
		Map<String, List<FileInfo>> map = new HashMap<>();
		for (FileInfo fi : list) {
			String date = simpleDates.getSdf_ymd_minus().format(fi.getDate());
			map.computeIfAbsent(date, ignored -> new ArrayList<>()).add(fi);
		}
		return map;
	}

}
