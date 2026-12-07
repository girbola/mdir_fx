package com.girbola;
/*
 * Constants
 */
public enum MDir_Stylesheets_Constants {

	//======== Styling CSS file names=================
	DATEFIXER("dateFixer.css"),
	DIALOGS("dialogs.css"),
    MAINSTYLE("mainStyle.css"),
    CONTROLS("controls.css"),
	PALETTE("palette.css");
	//======== Styling CSS file names============ ENDS
	
	MDir_Stylesheets_Constants(String type) {
		this.type = type;
	}

	private String type;

	public String getType() {
		return this.type;
	}

}
